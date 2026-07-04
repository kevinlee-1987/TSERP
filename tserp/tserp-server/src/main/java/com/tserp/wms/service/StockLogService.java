package com.tserp.wms.service;

import com.tserp.api.enums.StockAction;

/**
 * 库存流水埋点（任何库存变动必须经此记录）
 *
 * @author tserp
 */
public interface StockLogService {

    void record(String itemCode, StockAction action, Long fromLocationId, Long toLocationId,
                Long operatorId, String refNo);
}
