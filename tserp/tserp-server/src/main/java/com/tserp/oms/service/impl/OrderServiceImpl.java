package com.tserp.oms.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.order.OrderVO;
import com.tserp.api.enums.ListingMode;
import com.tserp.api.enums.OrderStatus;
import com.tserp.api.enums.StockAction;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.ChannelOrderDTO;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.oms.entity.Order;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.oms.mapper.OrderMapper;
import com.tserp.oms.service.OrderService;
import com.tserp.product.entity.Listing;
import com.tserp.product.service.ListingService;
import com.tserp.product.sync.StockSyncPublisher;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.redisson.api.RLock;
import org.redisson.api.RedissonClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.concurrent.TimeUnit;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OrderServiceImpl implements OrderService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ListingService listingService;
    private final BookItemService bookItemService;
    private final StockLogService stockLogService;
    private final BookCatalogService catalogService;
    private final RedissonClient redissonClient;
    private final StockSyncPublisher stockSyncPublisher;
    private final com.tserp.infra.alert.AlertService alertService;
    private final com.tserp.oms.recipient.RecipientGateway recipientGateway;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long ingest(String channel, ChannelOrderDTO dto) {
        // 幂等：同渠道同单号只入一次
        Long exists = orderMapper.selectCount(Wrappers.<Order>lambdaQuery()
                .eq(Order::getChannel, channel)
                .eq(Order::getChannelOrderNo, dto.getChannelOrderNo()));
        if (exists > 0) {
            log.info("订单已存在, 跳过: {}/{}", channel, dto.getChannelOrderNo());
            return null;
        }

        Listing listing = listingService.findByChannelItemId(dto.getChannelItemId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND,
                        "平台商品未关联本系统链接: " + dto.getChannelItemId()));

        // 锁定 book_item（T4.2 在此之上加 Redisson 锁 + 跨渠道联动 + 超卖异常队列）
        BookItem locked = allocate(listing);

        Order order = new Order();
        order.setChannel(channel);
        order.setShopId(listing.getShopId());
        order.setChannelOrderNo(dto.getChannelOrderNo());
        order.setBuyerNick(dto.getBuyerNick());
        order.setAmount(dto.getPrice());
        order.setFreight(dto.getFreight());
        order.setStatus((locked != null ? OrderStatus.WAIT_SHIP : OrderStatus.REFUNDING).name());
        order.setPaidAt(dto.getPaidAt());
        orderMapper.insert(order);

        // 收件人交敏感网关封装入库（主库只落密文/隐私号，明文不落库；硬约束6）
        recipientGateway.store(order.getId(), dto.getRecipient());

        if (locked != null) {
            OrderItem item = new OrderItem();
            item.setOrderId(order.getId());
            item.setBookItemId(locked.getId());
            item.setListingId(listing.getId());
            item.setPrice(dto.getPrice());
            orderItemMapper.insert(item);
            stockLogService.record(locked.getItemCode(), StockAction.LOCK, locked.getLocationId(),
                    null, null, "ORDER:" + dto.getChannelOrderNo());
            log.info("订单 {} 锁定 {} ({}模式)", dto.getChannelOrderNo(), locked.getItemCode(), listing.getMode());
        } else {
            log.error("超卖异常单: {}/{} 无可锁定库存, 已标记 REFUNDING 进人工处理队列",
                    channel, dto.getChannelOrderNo());
            alertService.alert("超卖异常单",
                    String.format("%s/%s 出单时无可锁定库存(%s %s), 已标记 REFUNDING 待客服处理",
                            channel, dto.getChannelOrderNo(),
                            listing.getIsbn13(), listing.getConditionGrade()));
        }

        // 防超卖联动（6.2 步骤2-3）：发 STOCK_SYNC_EVENT（事务提交后投递），
        // 可售数由消费端处理时重算，避免并发事务下发布快照失真
        if (ListingMode.SINGLE.name().equals(listing.getMode())) {
            if (locked != null) {
                stockSyncPublisher.publishSingleSold(listing.getId());
            }
        } else {
            stockSyncPublisher.publishAggrSync(listing.getIsbn13(), listing.getConditionGrade());
        }
        return order.getId();
    }

    /**
     * SINGLE 锁指定册；AGGR 在 Redisson 锁内按 FIFO 条件锁定（6.2 步骤1，
     * 双保险：分布式锁串行化同组合分配 + 条件更新兜底）；返回 null=无可用库存(超卖)
     */
    private BookItem allocate(Listing listing) {
        if (ListingMode.SINGLE.name().equals(listing.getMode())) {
            return bookItemService.findById(listing.getBookItemId())
                    .filter(item -> bookItemService.tryLock(item.getId()))
                    .orElse(null);
        }
        RLock lock = redissonClient.getLock(
                "tserp:alloc:" + listing.getIsbn13() + ":" + listing.getConditionGrade());
        lock.lock(10, TimeUnit.SECONDS);
        try {
            for (BookItem candidate : bookItemService.listInStockFifo(
                    listing.getIsbn13(), listing.getConditionGrade())) {
                if (bookItemService.tryLock(candidate.getId())) {
                    return candidate;
                }
            }
            return null;
        } finally {
            try {
                lock.unlock();
            } catch (IllegalMonitorStateException e) {
                // 租约到期自动释放
            }
        }
    }

    @Override
    public PageVO<OrderVO> page(long current, long size, String channel, String status) {
        Page<Order> page = orderMapper.selectPage(new Page<>(current, size),
                Wrappers.<Order>lambdaQuery()
                        .eq(CharSequenceUtil.isNotBlank(channel), Order::getChannel, channel)
                        .eq(CharSequenceUtil.isNotBlank(status), Order::getStatus, status)
                        .orderByDesc(Order::getId));

        List<Long> orderIds = page.getRecords().stream().map(Order::getId).toList();
        Map<Long, List<OrderItem>> itemsByOrder = orderIds.isEmpty() ? Map.of()
                : orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                        .in(OrderItem::getOrderId, orderIds))
                .stream().collect(Collectors.groupingBy(OrderItem::getOrderId));

        return new PageVO<>(page.getRecords().stream()
                .map(o -> toVO(o, itemsByOrder.getOrDefault(o.getId(), List.of())))
                .toList(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public long countByStatus(OrderStatus status) {
        return orderMapper.selectCount(
                Wrappers.<Order>lambdaQuery().eq(Order::getStatus, status.name()));
    }

    private OrderVO toVO(Order order, List<OrderItem> items) {
        return OrderVO.builder()
                .id(order.getId())
                .channel(order.getChannel())
                .channelOrderNo(order.getChannelOrderNo())
                .buyerNick(order.getBuyerNick())
                .amount(order.getAmount())
                .freight(order.getFreight())
                .status(order.getStatus())
                .paidAt(order.getPaidAt())
                .createdAt(order.getCreatedAt())
                .items(items.stream().map(this::toItemVO).toList())
                .build();
    }

    private OrderVO.Item toItemVO(OrderItem item) {
        Optional<BookItem> bookItem = bookItemService.findById(item.getBookItemId());
        return OrderVO.Item.builder()
                .bookItemId(item.getBookItemId())
                .itemCode(bookItem.map(BookItem::getItemCode).orElse(null))
                .title(bookItem.flatMap(b -> catalogService.matchTitleOnly(b.getIsbn13())).orElse(null))
                .conditionGrade(bookItem.map(BookItem::getConditionGrade).orElse(null))
                .price(item.getPrice())
                .build();
    }
}
