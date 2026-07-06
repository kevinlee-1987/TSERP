package com.tserp.finance.controller;

import com.tserp.api.dto.purchase.PurchaseBatchCreateRequest;
import com.tserp.api.dto.purchase.PurchaseBatchVO;
import com.tserp.api.dto.purchase.SupplierDTO;
import com.tserp.common.result.Result;
import com.tserp.finance.service.PurchaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

/**
 * PDA 采购批次：分拣开工前选/建批次，之后入库带 batchId 归集（按批次/供应商算孔网估值）。
 *
 * @author tserp
 */
@Tag(name = "PDA-采购批次")
@RestController
@RequestMapping("/api/pda/purchase")
@RequiredArgsConstructor
public class PdaPurchaseController {

    private final PurchaseService purchaseService;

    @Operation(summary = "供应商列表", description = "现场新建批次时选供应商")
    @GetMapping("/suppliers")
    public Result<List<SupplierDTO>> suppliers() {
        return Result.ok(purchaseService.supplierList());
    }

    @Operation(summary = "在开批次列表", description = "status=receiving，分拣时选一个归集扫入的书")
    @GetMapping("/open-batches")
    public Result<List<PurchaseBatchVO>> openBatches() {
        return Result.ok(purchaseService.batchPage(1, 200, "receiving").getRecords());
    }

    @Operation(summary = "现场新建批次", description = "选供应商即可建（重量/成本可后补），返回 batchNo/id 供分拣选用")
    @PostMapping("/batch")
    public Result<PurchaseBatchVO> createBatch(@Valid @RequestBody PurchaseBatchCreateRequest req) {
        return Result.ok(purchaseService.batchCreate(req));
    }
}
