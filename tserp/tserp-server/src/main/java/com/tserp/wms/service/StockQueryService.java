package com.tserp.wms.service;

import java.util.List;
import java.util.Map;

/**
 * 库存查询（跨模块只暴露 Service 接口，禁止外模块访问 BookItemMapper）
 *
 * @author tserp
 */
public interface StockQueryService {

    /** 在库(IN_STOCK) ISBN 去重列表 — 夜间价格预抓的范围（03 文档 6.3 抓取范围铁律） */
    List<String> listInStockIsbn();

    /** 同 ISBN 各品相在库数量，如 {"P9":3,"P8":5} — scan 返回 inStockCount */
    Map<String, Integer> countInStockByGrade(String isbn13);

    /** 可定价册（INBOUND/IN_STOCK）— 定价规则批量重算的范围 */
    List<com.tserp.wms.entity.BookItem> listPriceableItems();

    /** 更新单册参考价（批量重算用） */
    void updateRefPrice(Long itemId, java.math.BigDecimal refPrice);

    /** 批次内全部册 ID（按 ID 升序，结批分摊差额记末件依赖此顺序） */
    List<Long> listItemIdsByBatch(Long purchaseBatchId);

    /** 批量更新成本分摊（结批用） */
    void updateCostAllocated(java.util.Collection<Long> itemIds, java.math.BigDecimal cost);

    /** 全部在库册（待上架队列聚合用） */
    List<com.tserp.wms.entity.BookItem> listInStockItems();

    /** 批次孔网估值聚合：Σ ref_price + 册数（采购批次估值展示 / 报表按批次筛用） */
    List<com.tserp.api.dto.purchase.BatchValueStat> aggregateByBatch(java.util.Collection<Long> batchIds);
}
