package com.tserp.oms.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.common.result.Result;
import com.tserp.oms.entity.ShipmentCallback;
import com.tserp.oms.service.ShipmentCallbackService;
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
 * Admin 发货回传补传队列：查看 + 人工补传。
 *
 * @author tserp
 */
@Tag(name = "Admin-发货补传")
@RestController
@RequestMapping("/api/admin/shipment-callback")
@RequiredArgsConstructor
public class AdminShipmentCallbackController {

    private final ShipmentCallbackService shipmentCallbackService;

    @Operation(summary = "补传队列分页", description = "可按状态(PENDING/SUCCESS/FAILED)过滤")
    @GetMapping("/page")
    public Result<PageVO<ShipmentCallback>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status) {
        return Result.ok(shipmentCallbackService.page(current, size, status));
    }

    @Operation(summary = "人工补传单条", description = "可重试已 FAILED 的任务")
    @PostMapping("/{id}/retry")
    public Result<Void> retry(@PathVariable Long id) {
        shipmentCallbackService.retryOne(id);
        return Result.ok();
    }
}
