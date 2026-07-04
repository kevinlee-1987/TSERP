package com.tserp.api.dto.pricing;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.Map;

/**
 * 定价规则（前端表单化编辑：品相→系数行）
 *
 * @author tserp
 */
@Data
@Schema(description = "定价规则")
public class PricingRuleDTO {

    @Schema(description = "为空新增，非空更新")
    private Long id;

    @Schema(description = "作用域", allowableValues = {"global", "category", "isbn"})
    @NotNull
    private String scope = "global";

    @Schema(description = "isbn 作用域填 ISBN-13；global 留空")
    private String scopeValue;

    @Schema(description = "品相系数表，如 {\"NEW\":1.2,\"P9\":1.0}")
    @NotEmpty(message = "品相系数不能为空")
    private Map<String, BigDecimal> gradeFactors;

    @Schema(description = "收购系数（建议收购价 = 参考价 × 该系数）")
    @NotNull
    @DecimalMin(value = "0.01", message = "收购系数需大于0")
    private BigDecimal buyFactor;

    @Schema(description = "保底价")
    @NotNull
    private BigDecimal floorPrice;

    @Schema(description = "在售数低于该值判定稀缺书")
    @NotNull
    private Integer rareOnsaleThreshold;

    private Boolean enabled = true;
}
