package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 售后单：REFUND 仅退款 / RETURN 退货（退货需质检 → 重上架或报废）
 *
 * @author tserp
 */
@Data
@TableName("after_sale")
public class AfterSale {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;

    /** REFUND/RETURN */
    private String type;

    private String reason;

    /** RESALE 重上架 / SCRAP 报废（质检后回填） */
    private String recheckResult;

    /** PENDING/DONE */
    private String status;

    private LocalDateTime createdAt;
}
