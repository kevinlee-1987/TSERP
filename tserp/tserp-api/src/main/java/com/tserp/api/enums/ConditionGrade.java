package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 品相枚举，DB 存 name 字符串
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum ConditionGrade {

    NEW("全新"),
    P10("十品"),
    P9("九品"),
    P8("八品"),
    P7("七品"),
    P6("六品及以下");

    private final String label;
}
