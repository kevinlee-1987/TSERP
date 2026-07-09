package com.tserp.finance.controller;

import com.tserp.api.dto.report.ReportVOs;
import com.tserp.common.result.Result;
import com.tserp.finance.service.ReportService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 报表（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-报表")
@RestController
@RequestMapping("/api/admin/report")
@RequiredArgsConstructor
public class AdminReportController {

    private final ReportService reportService;

    @Operation(summary = "进销存日报", description = "近 N 天入库/出库/销售额")
    @GetMapping("/daily")
    public Result<List<ReportVOs.DailyRow>> daily(@RequestParam(defaultValue = "30") int days) {
        return Result.ok(reportService.daily(days));
    }

    @Operation(summary = "利润报表", description = "dim=channel/batch")
    @GetMapping("/profit")
    public Result<List<ReportVOs.ProfitRow>> profit(@RequestParam(defaultValue = "channel") String dim) {
        return Result.ok(reportService.profit(dim));
    }

    @Operation(summary = "库龄分布")
    @GetMapping("/aging")
    public Result<List<ReportVOs.AgingRow>> aging() {
        return Result.ok(reportService.aging());
    }

    @Operation(summary = "分拣人效")
    @GetMapping("/sorter-kpi")
    public Result<List<ReportVOs.SorterKpiRow>> sorterKpi(@RequestParam(defaultValue = "7") int days) {
        return Result.ok(reportService.sorterKpi(days));
    }

    @Operation(summary = "进货估值-供应商维度", description = "各供应商孔网估值(Σ参考价) vs 成本 + 毛估")
    @GetMapping("/purchase-value")
    public Result<List<ReportVOs.PurchaseValueRow>> purchaseValue() {
        return Result.ok(reportService.purchaseValue());
    }
}
