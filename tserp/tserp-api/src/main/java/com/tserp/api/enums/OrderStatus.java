package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 订单状态，DB 存 name 字符串
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum OrderStatus {

    WAIT_PAY("待付款"),
    WAIT_SHIP("待发货"),
    SHIPPED("已发货"),
    FINISHED("已完成"),
    REFUNDING("退款中"),
    CLOSED("已关闭");

    private final String label;
}
