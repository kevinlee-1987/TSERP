package com.tserp.inbound.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.inbound.RejectLogVO;
import com.tserp.common.result.Result;
import com.tserp.inbound.service.RejectLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin 打回/报废台账查询。
 *
 * @author tserp
 */
@Tag(name = "Admin-打回报废台账")
@RestController
@RequestMapping("/api/admin/reject")
@RequiredArgsConstructor
public class AdminRejectController {

    private final RejectLogService rejectLogService;

    @Operation(summary = "台账分页", description = "可按 ISBN/决定(REJECT/SCRAP)过滤")
    @GetMapping("/ledger")
    public Result<PageVO<RejectLogVO>> ledger(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String isbn,
            @RequestParam(required = false) String decision) {
        return Result.ok(rejectLogService.ledger(current, size, isbn, decision));
    }
}
