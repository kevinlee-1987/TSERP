package com.tserp.finance.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收书批次。receiving 收货中 → closed 已结批（触发成本分摊，见 03 文档 6.5）
 *
 * @author tserp
 */
@Data
@TableName("purchase_batch")
public class PurchaseBatch {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** PB + yyyyMMdd + 3位流水 */
    private String batchNo;

    private Long supplierId;

    private BigDecimal totalWeight;
    private Integer expectQty;
    private Integer actualQty;
    private BigDecimal totalCost;

    /** 结批时 = total_cost / actual_qty，保留4位 */
    private BigDecimal unitCost;

    /** receiving/closed */
    private String status;

    private LocalDateTime receivedAt;
    private LocalDateTime createdAt;
}
