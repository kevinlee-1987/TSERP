package com.tserp.catalog.external;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 第三方 ISBN API 返回的书目字段（聚合数据等）
 *
 * @author tserp
 */
@Data
@Builder
public class JuheBook {

    private String isbn13;
    private String title;
    private String subtitle;
    private String author;
    private String translator;
    private String publisher;
    private String edition;
    private Integer pubYear;
    private String format;
    private String binding;
    private Integer pages;
    private BigDecimal origPrice;
    private String coverUrl;
    private String summary;
}
