package com.tserp.channel.adapter;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 渠道侧订单（拉单/回调统一模型；先支持单品订单，多品拆单 TODO(BIZ)）
 *
 * @author tserp
 */
@Data
@Builder
public class ChannelOrderDTO {

    private String channelOrderNo;

    /** 平台商品ID，用于回查 listing */
    private String channelItemId;

    private int qty;
    private BigDecimal price;
    private BigDecimal freight;
    private String buyerNick;
    private LocalDateTime paidAt;
}
