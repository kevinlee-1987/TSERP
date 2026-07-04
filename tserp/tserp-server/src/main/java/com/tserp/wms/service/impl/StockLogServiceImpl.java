package com.tserp.wms.service.impl;

import com.tserp.api.enums.StockAction;
import com.tserp.wms.entity.StockLog;
import com.tserp.wms.mapper.StockLogMapper;
import com.tserp.wms.service.StockLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class StockLogServiceImpl implements StockLogService {

    private final StockLogMapper stockLogMapper;

    @Override
    public void record(String itemCode, StockAction action, Long fromLocationId, Long toLocationId,
                       Long operatorId, String refNo) {
        StockLog log = new StockLog();
        log.setItemCode(itemCode);
        log.setAction(action.name());
        log.setFromLocationId(fromLocationId);
        log.setToLocationId(toLocationId);
        log.setOperatorId(operatorId);
        log.setRefNo(refNo);
        stockLogMapper.insert(log);
    }
}
