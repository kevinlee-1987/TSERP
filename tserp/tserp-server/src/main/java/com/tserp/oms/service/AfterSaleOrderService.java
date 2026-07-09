package com.tserp.oms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.channel.adapter.ChannelAfterSaleDTO;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.oms.entity.AfterSaleOrder;
import com.tserp.oms.entity.Order;
import com.tserp.oms.mapper.AfterSaleOrderMapper;
import com.tserp.oms.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/**
 * 售后单（canonical）服务：AfterSaleAdapter 拉单/回调映射入库，(channel, channel_as_no) 幂等 upsert。
 * 平台售后处理（同意/拒绝/质检）联动一书一码（退货入库 + stock_log + 防超卖补货，经 {@link ReturnInboundService}）
 * 并回传平台（{@link com.tserp.channel.adapter.spi.AfterSaleAdapter}）。
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AfterSaleOrderService {

    /** 退货类型（会退货入库）；REFUND_ONLY 仅退款不涉及库存 */
    private static final java.util.Set<String> RETURN_TYPES =
            java.util.Set.of("RETURN_REFUND", "EXCHANGE");

    private final AfterSaleOrderMapper mapper;
    private final OrderMapper orderMapper;
    private final ChannelGateway channelGateway;
    private final ReturnInboundService returnInboundService;

    /** 从渠道售后 DTO 落 canonical 表；按平台订单号回查本地 order_id；幂等（重放覆盖状态）。 */
    public void ingest(String channel, ChannelAfterSaleDTO dto) {
        AfterSaleOrder o = new AfterSaleOrder();
        o.setChannel(channel);
        o.setChannelAsNo(dto.getChannelAfterSaleNo());
        o.setOrderId(resolveOrderId(channel, dto.getChannelOrderNo()));
        o.setType(dto.getType());
        o.setStatus(dto.getStatus());
        o.setReason(dto.getReason());
        o.setRefundAmount(dto.getRefundAmount());
        mapper.upsert(o);
        log.info("售后单入库 {}/{} type={} status={}", channel, dto.getChannelAfterSaleNo(),
                dto.getType(), dto.getStatus());
    }

    /**
     * 同意售后：PENDING→AGREED，回传平台同意，退货类型联动一书一码退货入库（SOLD→RETURN_CHECK）。
     * REFUND_ONLY 仅退款不动库存。质检重上架/报废走 {@link #recheck}。
     */
    @Transactional(rollbackFor = Exception.class)
    public void agree(Long id, Long operatorId) {
        AfterSaleOrder as = requirePending(id);
        if (RETURN_TYPES.contains(as.getType())) {
            if (as.getOrderId() == null) {
                throw new BizException(ErrorCode.PARAM_ERROR, "退货售后未关联本地订单，无法退货入库");
            }
            returnInboundService.receiveReturn(as.getOrderId(), "ASO:" + as.getId());
        }
        pushToChannel(as, true, null);
        as.setStatus("AGREED");
        mapper.updateById(as);
        log.info("售后同意 {}/{} type={}", as.getChannel(), as.getChannelAsNo(), as.getType());
    }

    /** 拒绝售后：PENDING→REJECTED，回传平台拒绝。 */
    @Transactional(rollbackFor = Exception.class)
    public void reject(Long id, String reason) {
        AfterSaleOrder as = requirePending(id);
        pushToChannel(as, false, reason);
        as.setStatus("REJECTED");
        as.setReason(reason);
        mapper.updateById(as);
        log.info("售后拒绝 {}/{}: {}", as.getChannel(), as.getChannelAsNo(), reason);
    }

    /**
     * 退货质检：AGREED→CLOSED。resale→册回 INBOUND(可降档,绑位后自动补货)；scrap→报废+LOSS。
     * 仅退货类型需质检。
     */
    @Transactional(rollbackFor = Exception.class)
    public void recheck(Long id, boolean resale, String newGrade, Long operatorId) {
        AfterSaleOrder as = mapper.selectById(id);
        if (as == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "售后单不存在: " + id);
        }
        if (!"AGREED".equals(as.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "售后单非已同意状态，不能质检: " + as.getStatus());
        }
        if (!RETURN_TYPES.contains(as.getType())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "仅退货类型需质检: " + as.getType());
        }
        returnInboundService.recheck(as.getOrderId(), resale, newGrade, operatorId, "ASO:" + as.getId());
        as.setStatus("CLOSED");
        mapper.updateById(as);
        log.info("售后质检完成 {}/{}: {}", as.getChannel(), as.getChannelAsNo(), resale ? "RESALE" : "SCRAP");
    }

    private AfterSaleOrder requirePending(Long id) {
        AfterSaleOrder as = mapper.selectById(id);
        if (as == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "售后单不存在: " + id);
        }
        if (!"PENDING".equals(as.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "售后单已处理: " + as.getStatus());
        }
        return as;
    }

    /** 回传平台同意/拒绝（渠道无售后能力则跳过，不阻断本地处理）。 */
    private void pushToChannel(AfterSaleOrder as, boolean agree, String reason) {
        if (!channelGateway.supports(as.getChannel(), Capability.AFTER_SALE)) {
            return;
        }
        try {
            if (agree) {
                channelGateway.afterSale(as.getChannel()).agree(as.getChannelAsNo());
            } else {
                channelGateway.afterSale(as.getChannel()).reject(as.getChannelAsNo(), reason);
            }
        } catch (Exception e) {
            log.warn("售后回传平台失败 {}/{}: {}", as.getChannel(), as.getChannelAsNo(), e.getMessage());
        }
    }

    public PageVO<AfterSaleOrder> page(long current, long size, String channel, String status) {
        IPage<AfterSaleOrder> p = mapper.selectPage(new Page<>(current, size),
                Wrappers.<AfterSaleOrder>lambdaQuery()
                        .eq(channel != null && !channel.isBlank(), AfterSaleOrder::getChannel, channel)
                        .eq(status != null && !status.isBlank(), AfterSaleOrder::getStatus, status)
                        .orderByDesc(AfterSaleOrder::getId));
        return new PageVO<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize());
    }

    private Long resolveOrderId(String channel, String channelOrderNo) {
        if (channelOrderNo == null || channelOrderNo.isBlank()) {
            return null;
        }
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getChannel, channel)
                .eq(Order::getChannelOrderNo, channelOrderNo)
                .last("LIMIT 1"));
        return order == null ? null : order.getId();
    }
}
