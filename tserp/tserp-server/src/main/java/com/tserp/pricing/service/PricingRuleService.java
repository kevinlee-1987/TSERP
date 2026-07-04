package com.tserp.pricing.service;

import com.tserp.api.dto.pricing.PricingRuleDTO;

import java.util.List;

/**
 * 定价规则管理
 *
 * @author tserp
 */
public interface PricingRuleService {

    List<PricingRuleDTO> list();

    Long save(PricingRuleDTO dto);

    void toggle(Long id, boolean enabled);

    /**
     * 批量重算：对全部 INBOUND/IN_STOCK 的 book_item 按当前规则重算 ref_price
     *
     * @return 受影响册数
     */
    int recalc();
}
