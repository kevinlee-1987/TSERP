package com.tserp.api.dto.scan;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 孔网在售价格信息（T1.2 价格源接入后填充）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "孔网在售价格信息")
public class PriceInfoVO {

    private BigDecimal minPrice;
    private BigDecimal medianPrice;
    private Integer onSaleCount;
    @Schema(description = "快照抓取时间")
    private LocalDateTime capturedAt;
    @Schema(description = "快照超过30天为 true，PDA 显示「价格可能过期」")
    private Boolean stale;
}
