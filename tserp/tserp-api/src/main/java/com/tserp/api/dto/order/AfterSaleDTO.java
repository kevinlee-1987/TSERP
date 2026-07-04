package com.tserp.api.dto.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后单
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "售后单")
public class AfterSaleDTO {

    private Long id;
    private Long orderId;
    private String channelOrderNo;
    private String type;
    private String reason;
    private String recheckResult;
    private String status;
    private LocalDateTime createdAt;

    @Data
    @Schema(description = "创建售后")
    public static class CreateRequest {
        @NotNull(message = "订单不能为空")
        private Long orderId;

        @NotBlank(message = "类型不能为空")
        @Schema(allowableValues = {"REFUND", "RETURN"})
        private String type;

        private String reason;
    }

    @Data
    @Schema(description = "退货质检")
    public static class RecheckRequest {
        @NotBlank(message = "质检结果不能为空")
        @Schema(allowableValues = {"RESALE", "SCRAP"})
        private String result;

        @Schema(description = "重新判定的品相（可降档），RESALE 时可选")
        private String conditionGrade;
    }
}
