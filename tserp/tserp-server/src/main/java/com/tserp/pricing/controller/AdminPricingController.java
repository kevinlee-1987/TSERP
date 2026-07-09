package com.tserp.pricing.controller;

import com.tserp.api.dto.pricing.PricingRuleDTO;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.result.Result;
import com.tserp.common.util.IsbnUtil;
import com.tserp.pricing.job.PriceRefreshJob;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import com.tserp.pricing.service.PricingRuleService;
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
import java.util.Map;

/**
 * 定价-规则与价格源管理（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-定价")
@RestController
@RequestMapping("/api/admin/pricing")
@RequiredArgsConstructor
public class AdminPricingController {

    private final PriceRefreshJob priceRefreshJob;
    private final PriceService priceService;
    private final PriceFetchQueue fetchQueue;
    private final PricingRuleService pricingRuleService;
    private final com.tserp.pricing.job.MarkdownJob markdownJob;

    @Operation(summary = "规则列表")
    @GetMapping("/rule/list")
    public Result<List<PricingRuleDTO>> ruleList() {
        return Result.ok(pricingRuleService.list());
    }

    @Operation(summary = "保存规则", description = "品相系数码值必须为合法 ConditionGrade")
    @PostMapping("/rule/save")
    public Result<Long> ruleSave(@Valid @RequestBody PricingRuleDTO dto) {
        return Result.ok(pricingRuleService.save(dto));
    }

    @Operation(summary = "启用/停用规则")
    @PostMapping("/rule/{id}/toggle")
    public Result<Void> ruleToggle(@PathVariable Long id, @RequestParam boolean enabled) {
        pricingRuleService.toggle(id, enabled);
        return Result.ok();
    }

    @Operation(summary = "批量重算参考价", description = "对全部待上架/在库册按当前规则重算 ref_price，返回受影响册数")
    @PostMapping("/recalc")
    public Result<Map<String, Object>> recalc() {
        int affected = pricingRuleService.recalc();
        return Result.ok(Map.of("affected", affected));
    }

    @Operation(summary = "手动触发滞销降价", description = "按 markdown_policy 对超龄在售 AGGR 链接降价（夜间 Job 同逻辑）")
    @PostMapping("/markdown/trigger")
    public Result<Map<String, Object>> markdownTrigger() {
        return Result.ok(Map.of("affected", markdownJob.trigger()));
    }

    @Operation(summary = "手动触发批量价格预抓", description = "在库 ISBN 去重入低优先级队列（夜间 Job 同逻辑）")
    @PostMapping("/price-refresh/trigger")
    public Result<Map<String, Object>> trigger() {
        int count = priceRefreshJob.trigger();
        return Result.ok(Map.of("enqueued", count, "queuePending", fetchQueue.pendingCount()));
    }

    @Operation(summary = "手动触发全书目预抓", description = "全书目中缺价/过期的 ISBN 入队（每日 Job 同逻辑），交插件抓")
    @PostMapping("/price-refresh/enrich")
    public Result<Map<String, Object>> enrich() {
        int count = priceRefreshJob.enrichDaily();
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
