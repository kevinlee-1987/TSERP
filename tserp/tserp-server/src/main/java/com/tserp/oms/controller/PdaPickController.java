package com.tserp.oms.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.tserp.api.dto.wave.PickTaskVO;
import com.tserp.api.dto.wave.WaveVO;
import com.tserp.common.result.Result;
import com.tserp.infra.idempotent.IdempotentHelper;
import com.tserp.oms.service.WaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * PDA 拣货（03 文档 5.1）
 *
 * @author tserp
 */
@Tag(name = "PDA-拣货")
@RestController
@RequestMapping("/api/pda/pick")
@RequiredArgsConstructor
public class PdaPickController {

    private final WaveService waveService;
    private final IdempotentHelper idempotentHelper;

    @Operation(summary = "可领取波次")
    @GetMapping("/waves")
    public Result<List<WaveVO>> waves() {
        return Result.ok(waveService.claimable());
    }

    @Operation(summary = "领取波次")
    @PostMapping("/claim/{waveId}")
    public Result<WaveVO> claim(@PathVariable Long waveId) {
        return Result.ok(waveService.claim(waveId, StpUtil.getLoginIdAsLong()));
    }

    @Operation(summary = "下一个任务", description = "按库位路径 seq；无待拣任务返回 null=波次完成")
    @PostMapping("/next")
    public Result<PickTaskVO> next(@RequestParam Long waveId) {
        return Result.ok(waveService.nextTask(waveId).orElse(null));
    }

    @Operation(summary = "扫码核对", description = "错书拒绝；requestId 幂等")
    @PostMapping("/confirm")
    public Result<PickTaskVO> confirm(
            @RequestParam String requestId,
            @RequestParam Long taskId,
            @RequestParam String itemCode) {
        return Result.ok(idempotentHelper.execute(requestId, PickTaskVO.class,
                () -> waveService.confirm(taskId, itemCode)));
    }

    @Operation(summary = "缺书上报", description = "任务 LACK + 挂起订单 + 登记盘点告警")
    @PostMapping("/lack")
    public Result<Void> lack(@RequestParam String requestId, @RequestParam Long taskId) {
        long operatorId = StpUtil.getLoginIdAsLong();
        idempotentHelper.execute(requestId, String.class, () -> {
            waveService.reportLack(taskId, operatorId);
            return "OK";
        });
        return Result.ok();
    }
}
