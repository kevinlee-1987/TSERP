package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 图书实例状态（一书一码），DB 存 name 字符串
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum BookItemStatus {

    INBOUND("待上架"),
    IN_STOCK("在库"),
    LOCKED("锁定"),
    SOLD("已售"),
    RETURN_CHECK("退货质检"),
    SCRAP("报废");

    private final String label;
}
