package com.tserp.api.dto.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 发货请求（V1 手录单号+称重）
 *
 * @author tserp
 */
@Data
@Schema(description = "发货请求")
public class ShipRequest {

    @NotBlank(message = "快递公司不能为空")
    private String carrier;

    @NotBlank(message = "运单号不能为空")
    private String trackingNo;

    @Schema(description = "称重(kg)")
    private BigDecimal weight;

    @Schema(description = "快递费")
    private BigDecimal shipCost;

    @Schema(description = "包材费")
    private BigDecimal packCost;
}
