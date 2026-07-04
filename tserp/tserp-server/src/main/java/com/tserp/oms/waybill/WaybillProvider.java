package com.tserp.oms.waybill;

import java.util.Optional;

/**
 * 电子面单抽象（03 文档 3.3：快递鸟/菜鸟/拼多多电子面单）。
 * V1 为手录模式（empty → 由操作员录入单号）；真实面单 API 随渠道联调接入。
 *
 * @author tserp
 */
public interface WaybillProvider {

    /**
     * 为订单取号
     *
     * @return empty 表示当前 provider 不自动取号（手录）
     */
    Optional<Waybill> create(Long orderId, String carrier);

    record Waybill(String carrier, String trackingNo) {
    }
}
