package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 发货回传补传队列：pushShipment 失败落此，定时/人工重试至成功。
 *
 * @author tserp
 */
@Data
@TableName("shipment_callback")
public class ShipmentCallback {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;
    private String channel;
    private String channelOrderNo;
    private String carrier;
    private String trackingNo;
    /** PENDING / SUCCESS / FAILED */
    private String status;
    private Integer attempts;
    private String lastError;
    private LocalDateTime nextRetryAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
