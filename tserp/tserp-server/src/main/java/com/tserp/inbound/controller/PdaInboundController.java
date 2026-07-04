package com.tserp.inbound.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.tserp.api.dto.inbound.BindLocationRequest;
import com.tserp.api.dto.inbound.InboundRequest;
import com.tserp.api.dto.inbound.InboundVO;
import com.tserp.common.result.Result;
import com.tserp.inbound.service.InboundService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * PDA 分拣入库（03 文档 5.1）
 *
 * @author tserp
 */
@Tag(name = "PDA-分拣入库")
@RestController
@RequestMapping("/api/pda")
@RequiredArgsConstructor
public class PdaInboundController {

    private final InboundService inboundService;

    @Operation(summary = "确认入库", description = "幂等(requestId)；decision=IN 返回实例码与CPCL打印指令")
    @PostMapping("/inbound")
    public Result<InboundVO> inbound(@Valid @RequestBody InboundRequest req) {
        return Result.ok(inboundService.inbound(req, StpUtil.getLoginIdAsLong()));
    }

    @Operation(summary = "上架绑库位", description = "幂等；扫图书码+库位码，INBOUND → IN_STOCK")
    @PostMapping("/bind-location")
    public Result<Void> bindLocation(@Valid @RequestBody BindLocationRequest req) {
        inboundService.bindLocation(req, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }

    @Operation(summary = "号段预取", description = "离线盲收用，登录时申请（默认100，上限500）")
    @PostMapping("/inbound/code-segment")
    public Result<List<String>> codeSegment(@RequestParam(defaultValue = "100") int count) {
        return Result.ok(inboundService.codeSegment(count));
    }
}
