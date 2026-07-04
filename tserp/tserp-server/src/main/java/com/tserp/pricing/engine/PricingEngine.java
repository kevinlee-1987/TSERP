package com.tserp.pricing.engine;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.api.enums.ScanSuggestion;
import com.tserp.pricing.entity.PricingRule;
import com.tserp.pricing.mapper.PricingRuleMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.Map;

/**
 * 定价引擎（03 文档 6.1）：
 *   refPrice = 孔网中位价 × 品相系数（低于保底价取保底价）
 *   buyPrice = refPrice × 收购系数
 *   建议优先级: 黑名单REJECT > 保底价REJECT > 稀缺RARE > BUY；无价格数据 → MANUAL
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PricingEngine {

    private final PricingRuleMapper ruleMapper;

    /**
     * 计算参考价与建议（纯计算，价格获取由调用方负责，扫码用异步缓存价、重算/上架用强刷价）
     *
     * @param isbn13        用于规则匹配（isbn > global）
     * @param catalogStatus 书目状态，blacklist 直接 REJECT；可为 null（未建档）
     * @param origPrice     原定价，稀缺判定用（中位价>原定价 → RARE）；可为 null
     * @param grade         品相码（NEW/P10/P9/P8/P7/P6）
     * @param priceInfo     价格数据；null 时无定价依据 → MANUAL
     */
    public PricingResult evaluate(String isbn13, String catalogStatus, BigDecimal origPrice,
                                  String grade, PriceInfoVO priceInfo) {
        boolean blacklist = CatalogStatus.BLACKLIST.getCode().equals(catalogStatus);
        boolean stale = priceInfo != null && Boolean.TRUE.equals(priceInfo.getStale());

        if (priceInfo == null || priceInfo.getMedianPrice() == null) {
            // 冷启动/未收录：无定价依据，黑名单仍 REJECT，其余转人工
            return PricingResult.builder()
                    .suggestion(blacklist ? ScanSuggestion.REJECT : ScanSuggestion.MANUAL)
                    .stale(stale)
                    .build();
        }

        PricingRule rule = matchRule(isbn13);
        if (rule == null) {
            log.warn("无可用定价规则(含全局), isbn={}", isbn13);
            return PricingResult.builder().suggestion(ScanSuggestion.MANUAL).stale(stale).build();
        }

        BigDecimal factor = gradeFactor(rule, grade);
        BigDecimal median = priceInfo.getMedianPrice();
        BigDecimal rawRef = median.multiply(factor).setScale(2, RoundingMode.HALF_UP);
        BigDecimal floor = rule.getFloorPrice() == null ? BigDecimal.ZERO : rule.getFloorPrice();
        BigDecimal refPrice = rawRef.max(floor);
        BigDecimal buyPrice = refPrice.multiply(rule.getBuyFactor()).setScale(2, RoundingMode.HALF_UP);

        ScanSuggestion suggestion;
        if (blacklist) {
            suggestion = ScanSuggestion.REJECT;
        } else if (rawRef.compareTo(floor) <= 0) {
            // 计算价不高于保底价：不值得收
            suggestion = ScanSuggestion.REJECT;
        } else if (isRare(rule, priceInfo, origPrice)) {
            suggestion = ScanSuggestion.RARE;
        } else {
            suggestion = ScanSuggestion.BUY;
        }

        return PricingResult.builder()
                .refPrice(refPrice)
                .buyPrice(buyPrice)
                .suggestion(suggestion)
                .stale(stale)
                .build();
    }

    /** 规则匹配优先级: isbn > global（category 需书目分类字段，接入后补中间级） */
    private PricingRule matchRule(String isbn13) {
        PricingRule isbnRule = ruleMapper.selectOne(Wrappers.<PricingRule>lambdaQuery()
                .eq(PricingRule::getScope, "isbn")
                .eq(PricingRule::getScopeValue, isbn13)
                .eq(PricingRule::getEnabled, 1)
                .last("LIMIT 1"));
        if (isbnRule != null) {
            return isbnRule;
        }
        return ruleMapper.selectOne(Wrappers.<PricingRule>lambdaQuery()
                .eq(PricingRule::getScope, "global")
                .eq(PricingRule::getEnabled, 1)
                .orderByAsc(PricingRule::getId)
                .last("LIMIT 1"));
    }

    private BigDecimal gradeFactor(PricingRule rule, String grade) {
        Map<String, Object> factors = JSONUtil.parseObj(rule.getGradeFactors());
        Object factor = factors.get(grade);
        if (factor == null) {
            log.warn("规则 {} 缺品相 {} 系数, 按 1.0 计算", rule.getId(), grade);
            return BigDecimal.ONE;
        }
        return new BigDecimal(factor.toString());
    }

    private boolean isRare(PricingRule rule, PriceInfoVO priceInfo, BigDecimal origPrice) {
        Integer threshold = rule.getRareOnsaleThreshold();
        boolean fewOnSale = threshold != null && priceInfo.getOnSaleCount() != null
                && priceInfo.getOnSaleCount() < threshold;
        boolean aboveOrig = origPrice != null && origPrice.signum() > 0
                && priceInfo.getMedianPrice().compareTo(origPrice) > 0;
        return fewOnSale || aboveOrig;
    }
}
