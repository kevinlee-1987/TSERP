package com.tserp.api.dto.order;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * Mock 渠道订单注入（测试/联调）
 *
 * @author tserp
 */
@Data
@Schema(description = "Mock 订单注入请求")
public class MockOrderInjectRequest {

    @NotBlank
    @Schema(description = "渠道", example = "KONGFZ")
    private String channel;

    @NotBlank
    @Schema(description = "平台商品ID（listing.channelItemId）")
    private String channelItemId;

    @Schema(description = "成交价，缺省取 listing 售价")
    private BigDecimal price;

    private String buyerNick = "mock买家";
}
