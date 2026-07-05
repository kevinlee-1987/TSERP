package com.tserp.system.controller;

import com.tserp.common.result.Result;
import com.tserp.system.service.DashboardService;
import com.tserp.system.vo.DashboardStatsVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 工作台（03 文档 A3）。仅需登录，所有角色可见。
 *
 * @author tserp
 */
@Tag(name = "Admin-工作台")
@RestController
@RequestMapping("/api/admin/dashboard")
@RequiredArgsConstructor
public class AdminDashboardController {

    private final DashboardService dashboardService;

    @Operation(summary = "工作台统计卡片", description = "今日入库/待上架/待发货/异常单")
    @GetMapping("/stats")
    public Result<DashboardStatsVO> stats() {
        return Result.ok(dashboardService.stats());
    }
}
