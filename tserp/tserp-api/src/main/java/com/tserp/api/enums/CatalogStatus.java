package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 书目状态，DB 存 code 小写码值（与 DDL 默认值一致）
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum CatalogStatus {

    NORMAL("normal", "正常"),
    PENDING("pending", "待建档"),
    BLACKLIST("blacklist", "黑名单");

    private final String code;
    private final String label;
}
