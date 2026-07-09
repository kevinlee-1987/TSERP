package com.tserp.oms.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.common.result.Result;
import com.tserp.oms.entity.AfterSaleOrder;
import com.tserp.oms.service.AfterSaleOrderService;
import cn.dev33.satoken.stp.StpUtil;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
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

    @Operation(summary = "同意售后", description = "PENDING→AGREED；退货类型联动退货入库(SOLD→RETURN_CHECK)+回传平台")
    @PostMapping("/{id}/agree")
    public Result<Void> agree(@PathVariable Long id) {
        afterSaleOrderService.agree(id, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }

    @Operation(summary = "拒绝售后", description = "PENDING→REJECTED；回传平台")
    @PostMapping("/{id}/reject")
    public Result<Void> reject(@PathVariable Long id, @RequestParam(required = false) String reason) {
        afterSaleOrderService.reject(id, reason);
        return Result.ok();
    }

    @Operation(summary = "退货质检", description = "AGREED→CLOSED；resale 册回 INBOUND(可降档,自动补货) / scrap 报废+LOSS")
    @PostMapping("/{id}/recheck")
    public Result<Void> recheck(@PathVariable Long id,
                                @RequestParam boolean resale,
                                @RequestParam(required = false) String grade) {
        afterSaleOrderService.recheck(id, resale, grade, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }
}
