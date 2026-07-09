package com.tserp.acquisition.controller;

import com.tserp.acquisition.service.AcquisitionService;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.acquisition.AcquisitionLedgerVO;
import com.tserp.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin 收书台账查询（A4）。
 *
 * @author tserp
 */
@Tag(name = "Admin-收书台账")
@RestController
@RequestMapping("/api/admin/acquisition")
@RequiredArgsConstructor
public class AdminAcquisitionController {

    private final AcquisitionService acquisitionService;

    @Operation(summary = "台账分页", description = "可按 ISBN/收书员/决定(TAKEN/SKIPPED)过滤")
    @GetMapping("/ledger")
    public Result<PageVO<AcquisitionLedgerVO>> ledger(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String isbn,
            @RequestParam(required = false) Long buyerId,
            @RequestParam(required = false) String decision) {
        return Result.ok(acquisitionService.ledger(current, size, isbn, buyerId, decision));
    }
}
