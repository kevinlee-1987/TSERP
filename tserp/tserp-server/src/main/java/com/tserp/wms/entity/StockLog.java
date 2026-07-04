package com.tserp.wms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 库存流水（硬性约束1：任何库存变动必须写本表）
 *
 * @author tserp
 */
@Data
@TableName("stock_log")
public class StockLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String itemCode;

    /** INBOUND/MOVE/LOCK/UNLOCK/OUTBOUND/GAIN/LOSS/RETURN */
    private String action;

    private Long fromLocationId;
    private Long toLocationId;
    private Long operatorId;

    /** 关联单号：批次号/订单号/盘点计划号 */
    private String refNo;

    private LocalDateTime createdAt;
}
