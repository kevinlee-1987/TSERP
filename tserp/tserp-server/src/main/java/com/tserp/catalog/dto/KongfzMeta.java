package com.tserp.catalog.dto;

import java.math.BigDecimal;

/**
 * 孔网抓价插件顺带回填的书目元数据（补全 book_catalog 用）。
 * 全部可空——插件抓到几个填几个；合并策略 fill-if-blank，不覆盖已有非空字段。
 *
 * @author tserp
 */
public record KongfzMeta(
        String title,
        String author,
        String publisher,
        Integer pubYear,
        String binding,
        String format,
        Integer pages,
        BigDecimal origPrice,
        String coverUrl
) {
}
