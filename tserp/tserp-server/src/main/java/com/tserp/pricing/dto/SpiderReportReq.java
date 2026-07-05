package com.tserp.pricing.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 浏览器插件回填的某 ISBN 孔网在售价格（T1.2b）。
 *
 * @author tserp
 */
@Data
@Schema(description = "爬虫价格回填")
public class SpiderReportReq {

    @NotBlank
    private String isbn13;

    @Schema(description = "当页在售价格列表（元）")
    private List<BigDecimal> prices;

    @Schema(description = "在售家数；为空用 prices 数量兜底")
    private Integer onSaleCount;
}
