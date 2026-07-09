package com.tserp.channel.adapter;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 渠道售后单（channel 层 DTO，与平台无关）。
 * 后续 T6.2 落 canonical 表 after_sale_order 时以此为映射源。
 *
 * @author tserp
 */
@Data
@Builder
public class ChannelAfterSaleDTO {

    /** 平台售后单号 */
    private String channelAfterSaleNo;
    /** 关联平台订单号 */
    private String channelOrderNo;
    /** REFUND_ONLY / RETURN_REFUND / EXCHANGE */
    private String type;
    /** PENDING / AGREED / REJECTED / CLOSED */
    private String status;
    private String reason;
    private BigDecimal refundAmount;
}
