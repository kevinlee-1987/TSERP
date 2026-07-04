package com.tserp.wms.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wms.ItemDetailVO;
import com.tserp.api.dto.wms.StockAggVO;

import java.util.List;

/**
 * 库存查询视图（聚合 + 单册）
 *
 * @author tserp
 */
public interface StockViewService {

    /** 聚合视图分页：ISBN+品相 维度，含在库/锁定数与库位分布 */
    PageVO<StockAggVO> aggregatePage(long current, long size, String keyword);

    /** 某 ISBN+品相 下的单册列表 */
    List<ItemDetailVO> listItems(String isbn13, String conditionGrade);

    /** 单册详情（含全部 stock_log 时间线）；PDA 查询与 Web 详情共用 */
    ItemDetailVO itemDetail(String itemCode);

    /** 移库：IN_STOCK 册换库位 + stock_log(MOVE) */
    void move(String itemCode, String toLocationCode, Long operatorId);
}
