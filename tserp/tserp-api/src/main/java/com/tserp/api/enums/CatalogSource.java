package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 书目数据来源，DB 存 code 小写码值
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum CatalogSource {

    KONGFZ("kongfz", "孔夫子"),
    JUHE("juhe", "聚合数据"),
    MANUAL("manual", "人工"),
    AI("ai", "AI补全"),
    IMPORT("import", "批量导入"),
    OPENLIBRARY("openlibrary", "Open Library");

    private final String code;
    private final String label;
}
