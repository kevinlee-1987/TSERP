package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 销售渠道，DB 存 name 字符串
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum Channel {

    KONGFZ("孔夫子", false),
    PDD("拼多多", true),
    TAOBAO("淘宝", true),
    DOUYIN("抖店", true),
    ALIBABA_1688("阿里巴巴1688", true),
    DZY_RPA("多抓鱼(RPA)", false),
    ZZ_RPA("转转(RPA)", false);

    private final String label;
    /** 是否有官方开放平台 API（自用型应用）；false=批量模板/RPA 半自动通道 */
    private final boolean officialApi;
}
