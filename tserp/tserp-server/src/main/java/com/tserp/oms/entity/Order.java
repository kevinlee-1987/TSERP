package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 订单（uk: channel + channel_order_no 幂等去重）
 *
 * @author tserp
 */
@Data
@TableName("orders")
public class Order {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String channel;
    private Long shopId;
    private String channelOrderNo;
    private String buyerNick;

    /** 收件人密文 JSON；PDD 敏感数据仅存代理返回的脱敏+密文（硬性约束6） */
    private String receiverEnc;

    private BigDecimal amount;
    private BigDecimal freight;
    private BigDecimal platformFee;

    /** WAIT_PAY/WAIT_SHIP/SHIPPED/FINISHED/REFUNDING/CLOSED */
    private String status;

    private LocalDateTime paidAt;
    private LocalDateTime shippedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
