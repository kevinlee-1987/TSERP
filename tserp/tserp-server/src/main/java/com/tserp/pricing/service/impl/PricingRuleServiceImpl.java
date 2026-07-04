package com.tserp.pricing.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.dto.pricing.PricingRuleDTO;
import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.api.enums.ConditionGrade;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.util.IsbnUtil;
import com.tserp.pricing.engine.PricingEngine;
import com.tserp.pricing.engine.PricingResult;
import com.tserp.pricing.entity.PricingRule;
import com.tserp.pricing.mapper.PricingRuleMapper;
import com.tserp.pricing.service.PriceService;
import com.tserp.pricing.service.PricingRuleService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PricingRuleServiceImpl implements PricingRuleService {

    private final PricingRuleMapper ruleMapper;
    private final PricingEngine pricingEngine;
    private final PriceService priceService;
    private final StockQueryService stockQueryService;

    @Override
    public List<PricingRuleDTO> list() {
        return ruleMapper.selectList(Wrappers.<PricingRule>lambdaQuery().orderByAsc(PricingRule::getId))
                .stream().map(this::toDTO).toList();
    }

    @Override
    public Long save(PricingRuleDTO dto) {
        // 品相系数码值必须是合法枚举
        for (String grade : dto.getGradeFactors().keySet()) {
            try {
                ConditionGrade.valueOf(grade);
            } catch (IllegalArgumentException e) {
                throw new BizException(ErrorCode.PARAM_ERROR, "非法品相码: " + grade);
            }
        }
        if ("isbn".equals(dto.getScope())) {
            dto.setScopeValue(IsbnUtil.normalize(dto.getScopeValue()));
        } else if ("global".equals(dto.getScope())) {
            dto.setScopeValue(null);
        }

        PricingRule entity = new PricingRule();
        entity.setId(dto.getId());
        entity.setScope(dto.getScope());
        entity.setScopeValue(dto.getScopeValue());
        entity.setGradeFactors(JSONUtil.toJsonStr(dto.getGradeFactors()));
        entity.setBuyFactor(dto.getBuyFactor());
        entity.setFloorPrice(dto.getFloorPrice());
        entity.setRareOnsaleThreshold(dto.getRareOnsaleThreshold());
        entity.setEnabled(Boolean.FALSE.equals(dto.getEnabled()) ? 0 : 1);

        if (dto.getId() == null) {
            ruleMapper.insert(entity);
        } else {
            if (ruleMapper.selectById(dto.getId()) == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "规则不存在");
            }
            ruleMapper.updateById(entity);
        }
        return entity.getId();
    }

    @Override
    public void toggle(Long id, boolean enabled) {
        PricingRule rule = ruleMapper.selectById(id);
        if (rule == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "规则不存在");
        }
        rule.setEnabled(enabled ? 1 : 0);
        ruleMapper.updateById(rule);
    }

    @Override
    public int recalc() {
        List<BookItem> items = stockQueryService.listPriceableItems();
        // 同 ISBN 价格只查一次
        Map<String, Optional<PriceInfoVO>> priceCache = new HashMap<>();
        int affected = 0;
        for (BookItem item : items) {
            Optional<PriceInfoVO> price = priceCache.computeIfAbsent(
                    item.getIsbn13(), priceService::getPriceInfo);
            PricingResult result = pricingEngine.evaluate(
                    item.getIsbn13(), null, null, item.getConditionGrade(), price.orElse(null));
            BigDecimal newRef = result.getRefPrice();
            if (newRef != null && newRef.compareTo(
                    item.getRefPrice() == null ? BigDecimal.ZERO : item.getRefPrice()) != 0) {
                stockQueryService.updateRefPrice(item.getId(), newRef);
                affected++;
            }
        }
        log.info("批量重算完成: 扫描 {} 册, 更新 {} 册", items.size(), affected);
        return affected;
    }

    private PricingRuleDTO toDTO(PricingRule rule) {
        PricingRuleDTO dto = new PricingRuleDTO();
        dto.setId(rule.getId());
        dto.setScope(rule.getScope());
        dto.setScopeValue(rule.getScopeValue());
        dto.setGradeFactors(JSONUtil.parseObj(rule.getGradeFactors())
                .toBean(new cn.hutool.core.lang.TypeReference<Map<String, BigDecimal>>() {
                }));
        dto.setBuyFactor(rule.getBuyFactor());
        dto.setFloorPrice(rule.getFloorPrice());
        dto.setRareOnsaleThreshold(rule.getRareOnsaleThreshold());
        dto.setEnabled(rule.getEnabled() != null && rule.getEnabled() == 1);
        return dto;
    }
}
