package com.tserp.api.dto.order;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单视图
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "订单")
public class OrderVO {

    private Long id;
    private String channel;
    private String channelOrderNo;
    private String buyerNick;
    private BigDecimal amount;
    private BigDecimal freight;
    private String status;
    private LocalDateTime paidAt;
    private LocalDateTime createdAt;

    private List<Item> items;

    @Data
    @Builder
    @Schema(description = "订单明细")
    public static class Item {
        private Long bookItemId;
        private String itemCode;
        private String title;
        private String conditionGrade;
        private BigDecimal price;
    }
}
