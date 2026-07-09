package com.tserp.oms.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.ConditionGrade;
import com.tserp.api.enums.StockAction;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * 退货入库联动一书一码（硬约束1）：把「订单的册」在售后退货时按状态机搬回库存并写流水。
 * 由手工售后（{@code ShippingService}）与平台 canonical 售后（{@code AfterSaleOrderService}）共用，
 * 保证两条入口对 book_item 的状态迁移与 stock_log 完全一致。
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ReturnInboundService {

    private final OrderItemMapper orderItemMapper;
    private final BookItemService bookItemService;
    private final StockLogService stockLogService;

    /** 退货收货：订单各册 SOLD→RETURN_CHECK + RETURN 流水（缺册宽容跳过）。返回实际收货册数。 */
    @Transactional(rollbackFor = Exception.class)
    public int receiveReturn(Long orderId, String refTag) {
        int received = 0;
        for (OrderItem it : itemsOf(orderId)) {
            BookItem book = bookItemService.findById(it.getBookItemId()).orElse(null);
            if (book != null && bookItemService.receiveReturn(book.getId())) {
                stockLogService.record(book.getItemCode(), StockAction.RETURN,
                        null, null, null, refTag);
                received++;
            }
        }
        return received;
    }

    /**
     * 退货质检：resale → RETURN_CHECK→INBOUND（可降档，绑位后自动补货，成本不变）；
     * scrap → SCRAP + LOSS 流水。册不存在/状态不符即数据异常终止。
     */
    @Transactional(rollbackFor = Exception.class)
    public void recheck(Long orderId, boolean resale, String newGrade, Long operatorId, String refTag) {
        if (resale && newGrade != null && !newGrade.isBlank()) {
            try {
                ConditionGrade.valueOf(newGrade);
            } catch (IllegalArgumentException e) {
                throw new BizException(ErrorCode.PARAM_ERROR, "非法品相码: " + newGrade);
            }
        }
        for (OrderItem it : itemsOf(orderId)) {
            BookItem book = bookItemService.findById(it.getBookItemId())
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书实例不存在"));
            if (resale) {
                if (!bookItemService.recheckResale(book.getId(), newGrade)) {
                    throw new BizException(ErrorCode.PARAM_ERROR,
                            "册 " + book.getItemCode() + " 非退货质检状态");
                }
            } else {
                if (!bookItemService.recheckScrap(book.getId())) {
                    throw new BizException(ErrorCode.PARAM_ERROR,
                            "册 " + book.getItemCode() + " 非退货质检状态");
                }
                stockLogService.record(book.getItemCode(), StockAction.LOSS,
                        null, null, operatorId, refTag);
            }
        }
    }

    private List<OrderItem> itemsOf(Long orderId) {
        return orderItemMapper.selectList(
                Wrappers.<OrderItem>lambdaQuery().eq(OrderItem::getOrderId, orderId));
    }
}
