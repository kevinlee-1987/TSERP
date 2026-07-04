package com.tserp.api.dto.wms;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 库存聚合视图行（ISBN+品相 维度，04 文档 A3）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "库存聚合视图")
public class StockAggVO {

    private String isbn13;
    private String title;
    private String conditionGrade;

    @Schema(description = "在库数(IN_STOCK)")
    private Long inStockCount;

    @Schema(description = "锁定数(LOCKED)")
    private Long lockedCount;

    @Schema(description = "库位分布")
    private List<LocationCount> locationDist;

    @Data
    @Builder
    @Schema(description = "库位分布项")
    public static class LocationCount {
        private String locationCode;
        private Long count;
    }
}
