package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 扫码收购建议（03 文档 5.1/6.1）
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum ScanSuggestion {

    BUY("收"),
    REJECT("不收"),
    RARE("高价书，转人工定价"),
    MANUAL("转人工判断");

    private final String label;
}
