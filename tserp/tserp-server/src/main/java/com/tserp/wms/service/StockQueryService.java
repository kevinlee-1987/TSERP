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
}
