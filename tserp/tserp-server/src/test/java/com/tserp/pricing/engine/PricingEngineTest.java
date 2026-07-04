package com.tserp.pricing.engine;

import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.api.enums.ScanSuggestion;
import com.tserp.pricing.entity.PricingRule;
import com.tserp.pricing.mapper.PricingRuleMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * T1.3 AC：定价引擎 稀缺/黑名单/保底价/快照过期 四分支（03 文档 6.1）
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PricingEngineTest {

    private static final String ISBN = "9787020002207";

    @Mock
    private PricingRuleMapper ruleMapper;

    private PricingEngine engine;

    @BeforeEach
    void setUp() {
        engine = new PricingEngine(ruleMapper);
        // 默认返回全局规则: P9系数1.0, 收购0.30, 保底3.00, 稀缺阈值5
        when(ruleMapper.selectOne(any())).thenReturn(globalRule());
    }

    private PricingRule globalRule() {
        PricingRule rule = new PricingRule();
        rule.setId(1L);
        rule.setScope("global");
        rule.setGradeFactors("{\"NEW\":1.20,\"P10\":1.10,\"P9\":1.00,\"P8\":0.85,\"P7\":0.70,\"P6\":0.50}");
        rule.setBuyFactor(new BigDecimal("0.30"));
        rule.setFloorPrice(new BigDecimal("3.00"));
        rule.setRareOnsaleThreshold(5);
        rule.setEnabled(1);
        return rule;
    }

    private PriceInfoVO price(String median, int onSale, boolean stale) {
        return PriceInfoVO.builder()
                .medianPrice(new BigDecimal(median))
                .minPrice(new BigDecimal(median).multiply(new BigDecimal("0.6")))
                .onSaleCount(onSale)
                .capturedAt(stale ? LocalDateTime.now().minusDays(40) : LocalDateTime.now())
                .stale(stale)
                .build();
    }

    @Test
    @DisplayName("正常收购: refPrice=中位价×品相系数, buyPrice=refPrice×收购系数 → BUY")
    void normalBuy() {
        PricingResult r = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                new BigDecimal("59.70"), "P8", price("20.00", 15, false));

        assertEquals(new BigDecimal("17.00"), r.getRefPrice());   // 20×0.85
        assertEquals(new BigDecimal("5.10"), r.getBuyPrice());    // 17×0.30
        assertEquals(ScanSuggestion.BUY, r.getSuggestion());
    }

    @Test
    @DisplayName("分支1-稀缺: 在售数<阈值 → RARE; 中位价>原定价 → RARE")
    void rareBranch() {
        // 在售 3 家 < 阈值 5
        PricingResult few = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                new BigDecimal("59.70"), "P9", price("20.00", 3, false));
        assertEquals(ScanSuggestion.RARE, few.getSuggestion());

        // 中位价 80 > 原定价 59.70
        PricingResult above = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                new BigDecimal("59.70"), "P9", price("80.00", 20, false));
        assertEquals(ScanSuggestion.RARE, above.getSuggestion());
    }

    @Test
    @DisplayName("分支2-黑名单: 任何情况一律 REJECT（优先级最高）")
    void blacklistBranch() {
        // 即使稀缺也 REJECT
        PricingResult r = engine.evaluate(ISBN, CatalogStatus.BLACKLIST.getCode(),
                new BigDecimal("59.70"), "P9", price("80.00", 2, false));
        assertEquals(ScanSuggestion.REJECT, r.getSuggestion());

        // 无价格数据的黑名单同样 REJECT
        PricingResult noPrice = engine.evaluate(ISBN, CatalogStatus.BLACKLIST.getCode(),
                null, "P9", null);
        assertEquals(ScanSuggestion.REJECT, noPrice.getSuggestion());
    }

    @Test
    @DisplayName("分支3-保底价: 计算价≤保底价 → refPrice取保底价且 REJECT")
    void floorBranch() {
        // 中位价 4 × P6系数 0.5 = 2.00 ≤ 保底 3.00
        PricingResult r = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                new BigDecimal("10.00"), "P6", price("4.00", 30, false));

        assertEquals(new BigDecimal("3.00"), r.getRefPrice());
        assertEquals(ScanSuggestion.REJECT, r.getSuggestion());
    }

    @Test
    @DisplayName("分支4-快照过期: stale 透传为 true, 建议照常计算")
    void staleBranch() {
        PricingResult r = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                new BigDecimal("59.70"), "P9", price("20.00", 15, true));

        assertTrue(r.isStale());
        assertEquals(ScanSuggestion.BUY, r.getSuggestion());
        assertEquals(new BigDecimal("20.00"), r.getRefPrice());
    }

    @Test
    @DisplayName("无价格数据: 非黑名单 → MANUAL, refPrice=null")
    void noPriceManual() {
        PricingResult r = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                null, "P9", null);

        assertEquals(ScanSuggestion.MANUAL, r.getSuggestion());
        assertNull(r.getRefPrice());
    }

    @Test
    @DisplayName("规则优先级: isbn 级规则覆盖 global")
    void isbnRulePriority() {
        PricingRule isbnRule = globalRule();
        isbnRule.setId(2L);
        isbnRule.setScope("isbn");
        isbnRule.setScopeValue(ISBN);
        isbnRule.setGradeFactors("{\"P9\":2.00}");
        // 第一次查 isbn 规则命中，不再查 global
        when(ruleMapper.selectOne(any())).thenReturn(isbnRule);

        PricingResult r = engine.evaluate(ISBN, CatalogStatus.NORMAL.getCode(),
                null, "P9", price("20.00", 15, false));

        assertEquals(new BigDecimal("40.00"), r.getRefPrice());   // 20×2.0
    }
}
