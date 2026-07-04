package com.tserp.api.dto.scan;

import com.tserp.api.enums.ScanSuggestion;
import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * PDA 扫码响应（03 文档 5.1）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "PDA 扫码响应")
public class ScanVO {

    @Schema(description = "书目信息，未命中为 null（此时 suggestion=MANUAL）")
    private CatalogVO catalog;

    @Schema(description = "孔网价格信息，未命中快照为 null（T1.2 接入）")
    private PriceInfoVO priceInfo;

    @Schema(description = "参考售价（T1.3 定价引擎接入）")
    private BigDecimal refPrice;

    @Schema(description = "建议收购价（T1.3 定价引擎接入）")
    private BigDecimal buyPrice;

    private ScanSuggestion suggestion;

    @Schema(description = "同 ISBN 各品相在库数量，如 {\"P9\":3}")
    private Map<String, Integer> inStockCount;
}
