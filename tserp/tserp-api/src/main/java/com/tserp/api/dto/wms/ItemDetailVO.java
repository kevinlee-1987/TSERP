package com.tserp.api.dto.wms;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

/**
 * 单册详情（PDA 查询 / Web 单册展开共用）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "图书实例详情")
public class ItemDetailVO {

    @Schema(description = "book_item 主键（SINGLE 发布用）")
    private Long id;

    private String itemCode;
    private String isbn13;
    private String title;
    private String conditionGrade;
    private List<String> defectTags;
    private String status;
    private String locationCode;
    private BigDecimal costAllocated;
    private BigDecimal refPrice;
    private BigDecimal listPrice;
    private LocalDateTime inboundAt;

    @Schema(description = "库存流水时间线（详情接口返回）")
    private List<StockLogVO> logs;

    @Data
    @Builder
    @Schema(description = "库存流水")
    public static class StockLogVO {
        private String action;
        private String fromLocationCode;
        private String toLocationCode;
        private Long operatorId;
        private String refNo;
        private LocalDateTime createdAt;
    }
}
