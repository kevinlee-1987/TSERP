package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 售后单（canonical）：AfterSaleAdapter 拉单/回调落此，(channel, channel_as_no) 幂等去重。
 * 退货入库联动一书一码（回 book_item + stock_log）留 T6.3 真实适配器实现。
 *
 * @author tserp
 */
@Data
@TableName("after_sale_order")
public class AfterSaleOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String channel;
    /** 平台售后单号 */
    private String channelAsNo;
    private Long orderId;

    /** REFUND_ONLY/RETURN_REFUND/EXCHANGE */
    private String type;
    /** PENDING/AGREED/REJECTED/CLOSED */
    private String status;

    private String reason;
    private BigDecimal refundAmount;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
