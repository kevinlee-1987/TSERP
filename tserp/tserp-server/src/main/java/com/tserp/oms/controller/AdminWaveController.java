package com.tserp.oms.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wave.PickTaskVO;
import com.tserp.api.dto.wave.WaveVO;
import com.tserp.common.result.Result;
import com.tserp.oms.service.WaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * 波次管理（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-波次")
@RestController
@RequestMapping("/api/admin/wave")
@RequiredArgsConstructor
public class AdminWaveController {

    private final WaveService waveService;

    @Operation(summary = "创建波次", description = "勾选待发货订单，任务按库位路径排序")
    @PostMapping("/create")
    public Result<WaveVO> create(@RequestBody List<Long> orderIds) {
        return Result.ok(waveService.createWave(orderIds));
    }

    @Operation(summary = "波次分页")
    @GetMapping("/page")
    public Result<PageVO<WaveVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status) {
        return Result.ok(waveService.page(current, size, status));
    }

    @Operation(summary = "波次任务明细")
    @GetMapping("/{id}/tasks")
    public Result<List<PickTaskVO>> tasks(@PathVariable Long id) {
        return Result.ok(waveService.waveTasks(id));
    }
}
