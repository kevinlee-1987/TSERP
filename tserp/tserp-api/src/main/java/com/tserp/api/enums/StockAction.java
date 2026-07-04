package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 库存流水动作，DB 存 name 字符串。任何库存变动必须写 stock_log
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum StockAction {

    INBOUND("入库"),
    MOVE("移库"),
    LOCK("锁定"),
    UNLOCK("解锁"),
    OUTBOUND("出库"),
    GAIN("盘盈"),
    LOSS("盘亏"),
    RETURN("退货入库");

    private final String label;
}
