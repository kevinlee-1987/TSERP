package com.tserp.oms.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.order.AfterSaleDTO;
import com.tserp.api.dto.order.ShipRequest;

/**
 * 发货与售后（03 文档 3.3）
 *
 * @author tserp
 */
public interface ShippingService {

    /**
     * 发货：订单 SHIPPED + shipment 成本记录 + 全部明细册 SOLD +
     * stock_log(OUTBOUND) + 渠道发货回传
     */
    void ship(Long orderId, ShipRequest req, Long operatorId);

    /** 创建售后单；RETURN 类型将订单明细册置为退货质检中 */
    Long createAfterSale(AfterSaleDTO.CreateRequest req);

    /**
     * 退货质检：RESALE → 册回 INBOUND（可降档）走绑位重上架（自动补货/待上架队列）；
     * SCRAP → 报废。均写 stock_log。
     */
    void recheck(Long afterSaleId, AfterSaleDTO.RecheckRequest req, Long operatorId);

    PageVO<AfterSaleDTO> afterSalePage(long current, long size, String status);
}
