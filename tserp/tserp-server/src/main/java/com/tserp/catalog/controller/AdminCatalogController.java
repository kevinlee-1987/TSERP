package com.tserp.catalog.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.catalog.CatalogSaveRequest;
import com.tserp.api.dto.scan.CatalogVO;
import com.tserp.catalog.dto.IsbnImportReq;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.catalog.service.CopywritingService;
import com.tserp.catalog.vo.ImportResultVO;
import com.tserp.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.MediaType;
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
    private final CopywritingService copywritingService;

    @Operation(summary = "AI 生成简介草稿", description = "不落库；人工确认后随 save(summaryFromAi=true) 保存并标 source=ai")
    @PostMapping("/{id}/ai-summary")
    public Result<String> aiSummary(@PathVariable Long id) {
        return Result.ok(copywritingService.summaryDraft(id));
    }

    @Operation(summary = "AI 生成平台差异化标题草稿", description = "孔网重版本品相；拼多多/抖音重卖点")
    @PostMapping("/{id}/ai-title")
    public Result<String> aiTitle(@PathVariable Long id,
                                  @org.springframework.web.bind.annotation.RequestParam String channel) {
        return Result.ok(copywritingService.channelTitleDraft(id, channel));
    }

    @Operation(summary = "分页查询", description = "keyword 匹配 ISBN(精确)/书名/作者(模糊)；filled=补全状态(true已补全/false待补全)")
    @GetMapping("/page")
    public Result<PageVO<CatalogVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Boolean filled) {
        return Result.ok(catalogService.page(current, size, keyword, status, filled));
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

    @Operation(summary = "ISBN 批量导入", description = "分块提交(建议每批≤1000)；归一化+去重建档，灌书目主表供每日爬价")
    @PostMapping("/import")
    public Result<ImportResultVO> importIsbns(@RequestBody IsbnImportReq req) {
        return Result.ok(catalogService.importIsbns(req.getItems()));
    }

    @Operation(summary = "服务端大文件导入 ISBN", description = "上传清单/dump 文件(.txt/.csv)，服务端流式抽 ISBN-13 建档，应对几百万级")
    @PostMapping(value = "/import-file", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<ImportResultVO> importFile(
            @org.springframework.web.bind.annotation.RequestParam("file")
            org.springframework.web.multipart.MultipartFile file) throws java.io.IOException {
        return Result.ok(catalogService.importIsbnStream(file.getInputStream()));
    }

    @Operation(summary = "Open Library 书目回填", description = "上传 extract-openlibrary-books.py 产出的 TSV，服务端流式 fill-if-blank 补书名/作者/出版社/年/封面")
    @PostMapping(value = "/enrich-ol", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public Result<java.util.Map<String, Object>> enrichOl(
            @org.springframework.web.bind.annotation.RequestParam("file")
            org.springframework.web.multipart.MultipartFile file) throws java.io.IOException {
        int n = catalogService.enrichFromOpenLibrary(file.getInputStream());
        return Result.ok(java.util.Map.of("processed", n));
    }

    @Operation(summary = "待建档队列")
    @GetMapping("/pending")
    public Result<PageVO<CatalogVO>> pending(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size) {
        return Result.ok(catalogService.pendingPage(current, size));
    }
}
