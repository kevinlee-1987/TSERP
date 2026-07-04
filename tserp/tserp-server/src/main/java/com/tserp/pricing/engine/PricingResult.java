package com.tserp.pricing.engine;

import com.tserp.api.enums.ScanSuggestion;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 定价引擎输出
 *
 * @author tserp
 */
@Data
@Builder
public class PricingResult {

    /** 参考售价（无价格数据时为 null） */
    private BigDecimal refPrice;

    /** 建议收购价 */
    private BigDecimal buyPrice;

    private ScanSuggestion suggestion;

    /** 价格快照是否过期（>30天） */
    private boolean stale;
}
