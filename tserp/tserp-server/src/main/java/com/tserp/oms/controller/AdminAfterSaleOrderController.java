package com.tserp.oms.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.common.result.Result;
import com.tserp.oms.entity.AfterSaleOrder;
import com.tserp.oms.service.AfterSaleOrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin 售后单（canonical）分页。
 *
 * @author tserp
 */
@Tag(name = "Admin-售后单")
@RestController
@RequestMapping("/api/admin/after-sale-order")
@RequiredArgsConstructor
public class AdminAfterSaleOrderController {

    private final AfterSaleOrderService afterSaleOrderService;

    @Operation(summary = "售后单分页", description = "可按渠道 / 状态(PENDING/AGREED/REJECTED/CLOSED)过滤")
    @GetMapping("/page")
    public Result<PageVO<AfterSaleOrder>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String status) {
        return Result.ok(afterSaleOrderService.page(current, size, channel, status));
    }
}
