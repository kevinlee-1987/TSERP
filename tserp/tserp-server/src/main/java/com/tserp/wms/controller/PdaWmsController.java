package com.tserp.wms.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.tserp.api.dto.inbound.MoveRequest;
import com.tserp.api.dto.wms.ItemDetailVO;
import com.tserp.common.result.Result;
import com.tserp.infra.idempotent.IdempotentHelper;
import com.tserp.wms.service.StockViewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * PDA 移库/查询（03 文档 5.1）
 *
 * @author tserp
 */
@Tag(name = "PDA-移库查询")
@RestController
@RequestMapping("/api/pda")
@RequiredArgsConstructor
public class PdaWmsController {

    private final StockViewService stockViewService;
    private final IdempotentHelper idempotentHelper;

    @Operation(summary = "移库", description = "幂等；扫图书码+目标库位码，仅在库册可移")
    @PostMapping("/move")
    public Result<Void> move(@Valid @RequestBody MoveRequest req) {
        long operatorId = StpUtil.getLoginIdAsLong();
        idempotentHelper.execute(req.getRequestId(), String.class, () -> {
            stockViewService.move(req.getItemCode(), req.getToLocationCode(), operatorId);
            return "OK";
        });
        return Result.ok();
    }

    @Operation(summary = "单册查询", description = "扫图书码查详情，含库位/状态/流水时间线")
    @GetMapping("/item/{itemCode}")
    public Result<ItemDetailVO> item(@PathVariable String itemCode) {
        return Result.ok(stockViewService.itemDetail(itemCode));
    }
}
