package com.tserp.api.dto.listing;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 平台商品链接视图
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "平台商品链接")
public class ListingVO {

    private Long id;
    private String mode;
    private String isbn13;
    private String title;
    private String conditionGrade;
    private Long bookItemId;
    private String channel;
    private String channelItemId;
    private BigDecimal price;
    private Integer qty;
    private String status;
    private String failReason;
    private LocalDateTime syncedAt;
    private LocalDateTime createdAt;
}
