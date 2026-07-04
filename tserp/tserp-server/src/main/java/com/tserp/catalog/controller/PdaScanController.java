package com.tserp.catalog.controller;

import com.tserp.api.dto.scan.ScanRequest;
import com.tserp.api.dto.scan.ScanVO;
import com.tserp.catalog.service.ScanService;
import com.tserp.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * PDA 扫码（03 文档 5.1）
 *
 * @author tserp
 */
@Tag(name = "PDA-扫码")
@RestController
@RequestMapping("/api/pda")
@RequiredArgsConstructor
public class PdaScanController {

    private final ScanService scanService;

    @Operation(summary = "扫码识别", description = "书目三级匹配；全未命中自动入待建档队列并返回 suggestion=MANUAL")
    @PostMapping("/scan")
    public Result<ScanVO> scan(@Valid @RequestBody ScanRequest req) {
        return Result.ok(scanService.scan(req));
    }
}
