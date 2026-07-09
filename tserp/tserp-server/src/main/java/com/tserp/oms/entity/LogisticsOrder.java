package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 物流单（canonical，与平台无关）：管状态生命周期 + 轨迹；成本口径仍在 {@link Shipment}。
 * 发货回传时创建/更新（按 order_id 幂等），轨迹推进（IN_TRANSIT/SIGNED）留 LogisticsAdapter.queryTrace（T6.3+）。
 *
 * @author tserp
 */
@Data
@TableName("logistics_order")
public class LogisticsOrder {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;
    private String channel;
    private String carrier;
    private String trackingNo;

    /** CREATED/SHIPPED/IN_TRANSIT/SIGNED/EXCEPTION */
    private String status;

    private LocalDateTime pushedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
