package com.tserp.finance.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.purchase.PurchaseBatchCreateRequest;
import com.tserp.api.dto.purchase.PurchaseBatchVO;
import com.tserp.api.dto.purchase.SupplierDTO;
import com.tserp.common.result.Result;
import com.tserp.finance.service.PurchaseService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 采购收书（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-采购收书")
@RestController
@RequestMapping("/api/admin/purchase")
@RequiredArgsConstructor
public class AdminPurchaseController {

    private final PurchaseService purchaseService;

    @Operation(summary = "供应商列表")
    @GetMapping("/supplier/list")
    public Result<List<SupplierDTO>> supplierList() {
        return Result.ok(purchaseService.supplierList());
    }

    @Operation(summary = "保存供应商")
    @PostMapping("/supplier/save")
    public Result<Long> supplierSave(@Valid @RequestBody SupplierDTO dto) {
        return Result.ok(purchaseService.supplierSave(dto));
    }

    @Operation(summary = "删除供应商（逻辑删除）")
    @DeleteMapping("/supplier/{id}")
    public Result<Void> supplierDelete(@PathVariable Long id) {
        purchaseService.supplierDelete(id);
        return Result.ok();
    }

    @Operation(summary = "创建收书批次")
    @PostMapping("/batch")
    public Result<PurchaseBatchVO> batchCreate(@Valid @RequestBody PurchaseBatchCreateRequest req) {
        return Result.ok(purchaseService.batchCreate(req));
    }

    @Operation(summary = "批次分页")
    @GetMapping("/batch/page")
    public Result<PageVO<PurchaseBatchVO>> batchPage(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status) {
        return Result.ok(purchaseService.batchPage(current, size, status));
    }

    @Operation(summary = "结批", description = "触发成本分摊：单册保留2位，除不尽差额记末件")
    @PostMapping("/batch/{id}/close")
    public Result<Map<String, Object>> batchClose(@PathVariable Long id) {
        return Result.ok(Map.of("allocated", purchaseService.batchClose(id)));
    }
}
