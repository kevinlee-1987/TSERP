package com.tserp.product.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.listing.ListingVO;
import com.tserp.api.dto.listing.PendingListingVO;
import com.tserp.api.dto.listing.PublishRequest;
import com.tserp.channel.adapter.MockCallRecorder;
import com.tserp.common.result.Result;
import com.tserp.product.service.ListingService;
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

import java.util.List;

/**
 * 商品链接管理（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-商品链接")
@RestController
@RequestMapping("/api/admin/listing")
@RequiredArgsConstructor
public class AdminListingController {

    private final ListingService listingService;
    private final MockCallRecorder mockCallRecorder;

    @Operation(summary = "发布上架", description = "AGGR 自动统计 qty=在库数; 重复发布同组合被拦截")
    @PostMapping("/publish")
    public Result<List<ListingVO>> publish(@Valid @RequestBody PublishRequest req) {
        return Result.ok(listingService.publish(req));
    }

    @Operation(summary = "手动下架")
    @PostMapping("/{id}/offshelf")
    public Result<Void> offShelf(@PathVariable Long id) {
        listingService.offShelf(id);
        return Result.ok();
    }

    @Operation(summary = "链接分页")
    @GetMapping("/page")
    public Result<PageVO<ListingVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String status,
            @RequestParam(required = false) String mode) {
        return Result.ok(listingService.page(current, size, channel, status, mode));
    }

    @Operation(summary = "待上架队列", description = "在库但无活跃聚合链接的 ISBN+品相 组合（高价书建议 SINGLE）")
    @GetMapping("/pending")
    public Result<List<PendingListingVO>> pending() {
        return Result.ok(listingService.pending());
    }

    @Operation(summary = "Mock 渠道调用留痕", description = "联调用：查看各渠道收到的 publish/updateStock/offShelf")
    @GetMapping("/mock-calls")
    public Result<List<MockCallRecorder.MockCall>> mockCalls(
            @RequestParam(defaultValue = "50") int limit) {
        return Result.ok(mockCallRecorder.recent(limit));
    }
}
