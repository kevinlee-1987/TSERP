package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 平台商品链接状态，DB 存 name 字符串
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum ListingStatus {

    DRAFT("草稿"),
    PENDING("待审核"),
    ON_SALE("在售"),
    SOLD_OUT("售罄"),
    OFF_SHELF("下架"),
    FAILED("失败");

    private final String label;
}
