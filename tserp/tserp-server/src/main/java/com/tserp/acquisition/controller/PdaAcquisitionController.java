package com.tserp.acquisition.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.tserp.acquisition.service.AcquisitionService;
import com.tserp.api.dto.acquisition.AcquisitionIndexRow;
import com.tserp.api.dto.acquisition.AcquisitionLogReq;
import com.tserp.api.dto.acquisition.AcquisitionLogResult;
import com.tserp.api.dto.pricing.PricingRuleDTO;
import com.tserp.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * PDA 收书现场评估（A4）：离线索引下发 + 规则下发 + 台账上传。
 * 评估纯建议，不建 book_item、不动库存。
 *
 * @author tserp
 */
@Tag(name = "PDA-收书评估")
@RestController
@RequestMapping("/api/pda/acquisition")
@RequiredArgsConstructor
public class PdaAcquisitionController {

    private final AcquisitionService acquisitionService;

    @Operation(summary = "离线评估索引(增量)", description = "since=快照时间游标(epoch毫秒,0=全量)；循环拉到返回<limit为止。存 PDA 本地库")
    @GetMapping("/index")
    public Result<List<AcquisitionIndexRow>> index(
            @RequestParam(defaultValue = "0") long since,
            @RequestParam(defaultValue = "1000") int limit) {
        return Result.ok(acquisitionService.indexDelta(since, limit));
    }

    @Operation(summary = "定价规则下发", description = "PDA 端按此规则+现场品相本地算 收/不收/建议收购价")
    @GetMapping("/rules")
    public Result<List<PricingRuleDTO>> rules() {
        return Result.ok(acquisitionService.rules());
    }

    @Operation(summary = "收书台账上传", description = "离线队列批量上传；每条 requestId 唯一，重放幂等")
    @PostMapping("/log")
    public Result<AcquisitionLogResult> log(@Valid @RequestBody AcquisitionLogReq req) {
        return Result.ok(acquisitionService.log(req, StpUtil.getLoginIdAsLong()));
    }
}
