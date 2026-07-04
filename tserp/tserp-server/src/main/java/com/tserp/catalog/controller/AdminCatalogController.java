package com.tserp.catalog.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.catalog.CatalogSaveRequest;
import com.tserp.api.dto.scan.CatalogVO;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * 书目管理（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-书目中心")
@RestController
@RequestMapping("/api/admin/catalog")
@RequiredArgsConstructor
public class AdminCatalogController {

    private final BookCatalogService catalogService;

    @Operation(summary = "分页查询", description = "keyword 匹配 ISBN(精确)/书名/作者(模糊)")
    @GetMapping("/page")
    public Result<PageVO<CatalogVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status) {
        return Result.ok(catalogService.page(current, size, keyword, status));
    }

    @Operation(summary = "新增/编辑书目", description = "待建档记录人工补全后自动转正常")
    @PostMapping("/save")
    public Result<Long> save(@Valid @RequestBody CatalogSaveRequest req) {
        return Result.ok(catalogService.save(req));
    }

    @Operation(summary = "拉黑")
    @PostMapping("/{id}/blacklist")
    public Result<Void> blacklist(@PathVariable Long id) {
        catalogService.blacklist(id, true);
        return Result.ok();
    }

    @Operation(summary = "取消拉黑")
    @PostMapping("/{id}/unblacklist")
    public Result<Void> unblacklist(@PathVariable Long id) {
        catalogService.blacklist(id, false);
        return Result.ok();
    }

    @Operation(summary = "待建档队列")
    @GetMapping("/pending")
    public Result<PageVO<CatalogVO>> pending(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size) {
        return Result.ok(catalogService.pendingPage(current, size));
    }
}
