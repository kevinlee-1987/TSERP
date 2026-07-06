package com.tserp.api.dto.report;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 报表 VO 集（03 文档 5.2 报表）
 *
 * @author tserp
 */
public final class ReportVOs {

    private ReportVOs() {
    }

    @Data
    @Builder
    @Schema(description = "进销存日报行")
    public static class DailyRow {
        private String date;
        @Schema(description = "入库册数")
        private Long inboundCount;
        @Schema(description = "出库册数")
        private Long outboundCount;
        @Schema(description = "销售额")
        private BigDecimal salesAmount;
    }

    @Data
    @Builder
    @Schema(description = "利润行（dim=channel/batch）")
    public static class ProfitRow {
        @Schema(description = "维度值：渠道码或批次号")
        private String dimension;
        private Long orderCount;
        private Long itemCount;
        @Schema(description = "销售收入")
        private BigDecimal revenue;
        @Schema(description = "书成本(分摊)")
        private BigDecimal bookCost;
        @Schema(description = "平台费")
        private BigDecimal platformFee;
        @Schema(description = "快递+包材")
        private BigDecimal shipCost;
        @Schema(description = "利润 = 收入-书成本-平台费-快递包材")
        private BigDecimal profit;
    }

    @Data
    @Builder
    @Schema(description = "库龄分布行")
    public static class AgingRow {
        @Schema(description = "库龄档：0-30/31-60/61-90/90+")
        private String bucket;
        private Long itemCount;
        @Schema(description = "参考价值合计")
        private BigDecimal refValue;
    }

    @Data
    @Builder
    @Schema(description = "进货估值行（供应商维度）")
    public static class PurchaseValueRow {
        private Long supplierId;
        private String supplierName;
        @Schema(description = "批次数")
        private Long batchCount;
        @Schema(description = "入库册数")
        private Long itemCount;
        @Schema(description = "孔网估值 = Σ ref_price")
        private BigDecimal estValue;
        @Schema(description = "总成本(付供应商)")
        private BigDecimal totalCost;
        @Schema(description = "毛估 = 估值 − 成本")
        private BigDecimal gross;
    }

    @Data
    @Builder
    @Schema(description = "分拣人效行")
    public static class SorterKpiRow {
        private Long sorterId;
        private String sorterName;
        private String date;
        @Schema(description = "当日入库册数")
        private Long inboundCount;
    }
}
