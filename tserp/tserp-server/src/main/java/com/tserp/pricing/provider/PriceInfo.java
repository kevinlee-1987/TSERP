package com.tserp.pricing.provider;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 价格源返回的价格分布（内部模型；对外 VO 见 tserp-api PriceInfoVO）
 *
 * @author tserp
 */
@Data
@Builder
public class PriceInfo {

    private String isbn13;
    private BigDecimal minPrice;
    private BigDecimal medianPrice;
    private BigDecimal maxPrice;
    private Integer onSaleCount;
    private String source;
    private LocalDateTime capturedAt;
}
