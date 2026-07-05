package com.tserp.pricing.job;

import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.pricing.entity.PricingRule;
import com.tserp.pricing.mapper.PricingRuleMapper;
import com.tserp.product.service.ListingService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;

/**
 * 滞销自动降价 Job（PRD 3.4：库龄 > N 天进降价队列逐步降价）。
 * 规则来源 pricing_rule.markdown_policy: [{"ageDays":60,"discount":0.9},...]，
 * 折扣基于参考价（非现价），避免每日复利式降价。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class MarkdownJob {

    private final PricingRuleMapper ruleMapper;
    private final ListingService listingService;

    @Scheduled(cron = "${tserp.pricing.markdown-cron:0 30 3 * * ?}")
    public void nightlyMarkdown() {
        trigger();
    }

    /**
     * 手动触发入口
     *
     * @return 降价的链接数
     */
    public int trigger() {
        PricingRule global = ruleMapper.selectOne(Wrappers.<PricingRule>lambdaQuery()
                .eq(PricingRule::getScope, "global")
                .eq(PricingRule::getEnabled, 1)
                .orderByAsc(PricingRule::getId)
                .last("LIMIT 1"));
        if (global == null || global.getMarkdownPolicy() == null || global.getMarkdownPolicy().isBlank()) {
            log.info("滞销降价: 无 markdown_policy 配置, 跳过");
            return 0;
        }
        List<MarkdownTier> tiers = parseTiers(global.getMarkdownPolicy());
        if (tiers.isEmpty()) {
            return 0;
        }
        int affected = listingService.applyMarkdown(tiers);
        log.info("滞销降价完成: {} 个链接调价", affected);
        return affected;
    }

    private List<MarkdownTier> parseTiers(String policyJson) {
        JSONArray array = JSONUtil.parseArray(policyJson);
        return array.stream()
                .map(o -> (JSONObject) o)
                .map(o -> new MarkdownTier(o.getInt("ageDays"), o.getBigDecimal("discount")))
                .sorted(Comparator.comparingInt(MarkdownTier::ageDays).reversed())
                .toList();
    }

    /** 降价档：库龄 ≥ ageDays → 参考价 × discount */
    public record MarkdownTier(int ageDays, BigDecimal discount) {
    }
}
