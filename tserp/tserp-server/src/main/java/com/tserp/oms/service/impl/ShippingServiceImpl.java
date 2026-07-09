package com.tserp.oms.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.order.AfterSaleDTO;
import com.tserp.api.dto.order.ShipRequest;
import com.tserp.api.enums.ConditionGrade;
import com.tserp.api.enums.OrderStatus;
import com.tserp.api.enums.StockAction;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.oms.entity.AfterSale;
import com.tserp.oms.entity.Order;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.entity.Shipment;
import com.tserp.oms.mapper.AfterSaleMapper;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.oms.mapper.OrderMapper;
import com.tserp.oms.mapper.ShipmentMapper;
import com.tserp.oms.service.ShippingService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShippingServiceImpl implements ShippingService {

    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final ShipmentMapper shipmentMapper;
    private final AfterSaleMapper afterSaleMapper;
    private final BookItemService bookItemService;
    private final StockLogService stockLogService;
    private final ChannelGateway channelGateway;
    private final com.tserp.system.service.OperationLogService operationLogService;
    private final com.tserp.oms.service.ShipmentCallbackService shipmentCallbackService;
    private final com.tserp.oms.service.LogisticsOrderService logisticsOrderService;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void ship(Long orderId, ShipRequest req, Long operatorId) {
        Order order = requireOrder(orderId);
        if (!OrderStatus.WAIT_SHIP.name().equals(order.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "订单非待发货状态: " + order.getStatus());
        }
        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, orderId));
        if (items.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "订单无明细，不能发货");
        }

        // 明细册出库：LOCKED → SOLD（条件更新，状态不符即数据异常终止发货）
        for (OrderItem item : items) {
            BookItem book = bookItemService.findById(item.getBookItemId())
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书实例不存在"));
            if (!bookItemService.markSold(book.getId())) {
                throw new BizException(ErrorCode.PARAM_ERROR,
                        "册 " + book.getItemCode() + " 状态异常(" + book.getStatus() + ")，不能出库");
            }
            stockLogService.record(book.getItemCode(), StockAction.OUTBOUND,
                    book.getLocationId(), null, operatorId, "SHIP:" + order.getChannelOrderNo());
        }

        Shipment shipment = new Shipment();
        shipment.setOrderId(orderId);
        shipment.setCarrier(req.getCarrier());
        shipment.setTrackingNo(req.getTrackingNo());
        shipment.setWeight(req.getWeight());
        shipment.setShipCost(req.getShipCost());
        shipment.setPackCost(req.getPackCost());
        shipment.setShippedAt(LocalDateTime.now());
        shipmentMapper.insert(shipment);

        order.setStatus(OrderStatus.SHIPPED.name());
        order.setShippedAt(shipment.getShippedAt());
        orderMapper.updateById(order);

        // canonical 物流单：本地发货即建/更新为 SHIPPED（幂等，与成本口径 shipment 分离；轨迹推进留 T6.3）
        logisticsOrderService.onShipped(orderId, order.getChannel(), req.getCarrier(), req.getTrackingNo());

        // 发货回传渠道（Mock 阶段留痕；失败不回滚本地发货，告警人工补传 TODO(BIZ)）
        try {
            channelGateway.logistics(order.getChannel())
                    .pushShipment(order.getChannelOrderNo(), req.getCarrier(), req.getTrackingNo());
        } catch (Exception e) {
            // 本地发货不回滚；失败入补传队列，定时/人工重试至成功（不再仅打日志）
            log.error("发货回传失败 {}/{}: {}", order.getChannel(), order.getChannelOrderNo(), e.getMessage());
            shipmentCallbackService.recordFailure(order.getId(), order.getChannel(),
                    order.getChannelOrderNo(), req.getCarrier(), req.getTrackingNo(), e.getMessage());
        }
        operationLogService.record(operatorId, "oms", "ship",
                cn.hutool.json.JSONUtil.toJsonStr(java.util.Map.of(
                        "orderNo", order.getChannelOrderNo(),
                        "carrier", req.getCarrier(), "trackingNo", req.getTrackingNo())));
        log.info("订单 {} 已发货 {} 单号 {}", order.getChannelOrderNo(), req.getCarrier(), req.getTrackingNo());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public Long createAfterSale(AfterSaleDTO.CreateRequest req) {
        Order order = requireOrder(req.getOrderId());
        if (!"REFUND".equals(req.getType()) && !"RETURN".equals(req.getType())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "非法售后类型: " + req.getType());
        }
        AfterSale afterSale = new AfterSale();
        afterSale.setOrderId(order.getId());
        afterSale.setType(req.getType());
        afterSale.setReason(req.getReason());
        afterSale.setStatus("PENDING");
        afterSaleMapper.insert(afterSale);

        if ("RETURN".equals(req.getType())) {
            // 退货收货：SOLD → RETURN_CHECK + RETURN 流水
            List<OrderItem> items = orderItemMapper.selectList(
                    Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, order.getId()));
            for (OrderItem item : items) {
                bookItemService.findById(item.getBookItemId()).ifPresent(book -> {
                    if (bookItemService.receiveReturn(book.getId())) {
                        stockLogService.record(book.getItemCode(), StockAction.RETURN,
                                null, null, null, "AS:" + afterSale.getId());
                    }
                });
            }
        }
        order.setStatus(OrderStatus.REFUNDING.name());
        orderMapper.updateById(order);
        return afterSale.getId();
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public void recheck(Long afterSaleId, AfterSaleDTO.RecheckRequest req, Long operatorId) {
        AfterSale afterSale = afterSaleMapper.selectById(afterSaleId);
        if (afterSale == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "售后单不存在");
        }
        if (!"PENDING".equals(afterSale.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "售后单已处理");
        }
        if (!"RETURN".equals(afterSale.getType())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "仅退货单需要质检");
        }
        boolean resale = "RESALE".equals(req.getResult());
        if (!resale && !"SCRAP".equals(req.getResult())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "非法质检结果: " + req.getResult());
        }
        if (resale && CharSequenceUtil.isNotBlank(req.getConditionGrade())) {
            try {
                ConditionGrade.valueOf(req.getConditionGrade());
            } catch (IllegalArgumentException e) {
                throw new BizException(ErrorCode.PARAM_ERROR, "非法品相码: " + req.getConditionGrade());
            }
        }

        List<OrderItem> items = orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, afterSale.getOrderId()));
        for (OrderItem item : items) {
            BookItem book = bookItemService.findById(item.getBookItemId())
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书实例不存在"));
            if (resale) {
                // 回 INBOUND，PDA 重新绑位后 → IN_STOCK → 自动补货/待上架（退货重上架不改成本）
                if (!bookItemService.recheckResale(book.getId(), req.getConditionGrade())) {
                    throw new BizException(ErrorCode.PARAM_ERROR,
                            "册 " + book.getItemCode() + " 非退货质检状态");
                }
            } else {
                if (!bookItemService.recheckScrap(book.getId())) {
                    throw new BizException(ErrorCode.PARAM_ERROR,
                            "册 " + book.getItemCode() + " 非退货质检状态");
                }
                stockLogService.record(book.getItemCode(), StockAction.LOSS,
                        null, null, operatorId, "AS:" + afterSaleId);
            }
        }

        afterSale.setRecheckResult(req.getResult());
        afterSale.setStatus("DONE");
        afterSaleMapper.updateById(afterSale);

        Order order = requireOrder(afterSale.getOrderId());
        order.setStatus(OrderStatus.CLOSED.name());
        orderMapper.updateById(order);
        log.info("售后单 {} 质检完成: {}", afterSaleId, req.getResult());
    }

    @Override
    public PageVO<AfterSaleDTO> afterSalePage(long current, long size, String status) {
        Page<AfterSale> page = afterSaleMapper.selectPage(new Page<>(current, size),
                Wrappers.<AfterSale>lambdaQuery()
                        .eq(CharSequenceUtil.isNotBlank(status), AfterSale::getStatus, status)
                        .orderByDesc(AfterSale::getId));
        List<Long> orderIds = page.getRecords().stream().map(AfterSale::getOrderId).toList();
        Map<Long, String> orderNos = orderIds.isEmpty() ? Map.of()
                : orderMapper.selectBatchIds(orderIds).stream()
                        .collect(Collectors.toMap(Order::getId, Order::getChannelOrderNo));
        return new PageVO<>(page.getRecords().stream().map(a -> AfterSaleDTO.builder()
                        .id(a.getId()).orderId(a.getOrderId())
                        .channelOrderNo(orderNos.get(a.getOrderId()))
                        .type(a.getType()).reason(a.getReason())
                        .recheckResult(a.getRecheckResult()).status(a.getStatus())
                        .createdAt(a.getCreatedAt())
                        .build()).toList(),
                page.getTotal(), page.getCurrent(), page.getSize());
    }

    private Order requireOrder(Long orderId) {
        Order order = orderMapper.selectById(orderId);
        if (order == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单不存在");
        }
        return order;
    }
}
