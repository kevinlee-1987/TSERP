package com.tserp.pricing.controller;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.result.Result;
import com.tserp.common.util.IsbnUtil;
import com.tserp.pricing.job.PriceRefreshJob;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;

/**
 * 定价-价格源管理（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-价格源")
@RestController
@RequestMapping("/api/admin/pricing")
@RequiredArgsConstructor
public class AdminPricingController {

    private final PriceRefreshJob priceRefreshJob;
    private final PriceService priceService;
    private final PriceFetchQueue fetchQueue;

    @Operation(summary = "手动触发批量价格预抓", description = "在库 ISBN 去重入低优先级队列（夜间 Job 同逻辑）")
    @PostMapping("/price-refresh/trigger")
    public Result<Map<String, Object>> trigger() {
        int count = priceRefreshJob.trigger();
        return Result.ok(Map.of("enqueued", count, "queuePending", fetchQueue.pendingCount()));
    }

    @Operation(summary = "单 ISBN 强制实时刷新", description = "同步调价格源链，上架定价前用最新价")
    @PostMapping("/price-refresh/{isbn}")
    public Result<Map<String, Object>> refreshOne(@PathVariable String isbn) {
        String isbn13 = IsbnUtil.normalize(isbn);
        return priceService.refresh(isbn13)
                .<Result<Map<String, Object>>>map(info -> Result.ok(Map.of(
                        "isbn13", info.getIsbn13(),
                        "medianPrice", info.getMedianPrice(),
                        "onSaleCount", info.getOnSaleCount(),
                        "source", info.getSource())))
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "所有价格源均未命中该 ISBN"));
    }

    @Operation(summary = "抓取队列积压数")
    @GetMapping("/price-refresh/pending")
    public Result<Long> pending() {
        return Result.ok(fetchQueue.pendingCount());
    }
}
