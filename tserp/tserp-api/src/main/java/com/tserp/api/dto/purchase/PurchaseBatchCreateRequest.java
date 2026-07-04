package com.tserp.api.dto.purchase;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 创建收书批次
 *
 * @author tserp
 */
@Data
@Schema(description = "创建收书批次")
public class PurchaseBatchCreateRequest {

    private Long supplierId;

    @Schema(description = "总重量(kg)，按吨收书场景")
    private BigDecimal totalWeight;

    @Schema(description = "预估册数")
    private Integer expectQty;

    @NotNull(message = "批次总成本不能为空")
    @DecimalMin(value = "0", message = "总成本不能为负")
    @Schema(description = "批次总成本")
    private BigDecimal totalCost;
}
