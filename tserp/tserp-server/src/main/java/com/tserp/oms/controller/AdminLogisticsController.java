package com.tserp.oms.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.common.result.Result;
import com.tserp.oms.entity.LogisticsOrder;
import com.tserp.oms.service.LogisticsOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin 物流单（canonical）分页。
 *
 * @author tserp
 */
@Tag(name = "Admin-物流单")
@RestController
@RequestMapping("/api/admin/logistics")
@RequiredArgsConstructor
public class AdminLogisticsController {

    private final LogisticsOrderService logisticsOrderService;

    @Operation(summary = "物流单分页", description = "可按状态(CREATED/SHIPPED/IN_TRANSIT/SIGNED/EXCEPTION)过滤")
    @GetMapping("/page")
    public Result<PageVO<LogisticsOrder>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status) {
        return Result.ok(logisticsOrderService.page(current, size, status));
    }
}
