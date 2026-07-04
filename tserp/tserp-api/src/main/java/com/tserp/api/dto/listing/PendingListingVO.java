package com.tserp.api.dto.listing;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 待上架队列行：在库但尚无对应链接的 ISBN+品相 组合（04 文档 A3 上架工作台左侧）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "待上架项")
public class PendingListingVO {

    private String isbn13;
    private String title;
    private String conditionGrade;

    @Schema(description = "在库册数")
    private Long inStockCount;

    @Schema(description = "参考价（取组内最高）")
    private BigDecimal refPrice;

    @Schema(description = "建议模式：参考价达到高价阈值建议 SINGLE")
    private String suggestMode;
}
