package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 发货单（利润公式的快递/包材成本来源，03 文档 3.5）
 *
 * @author tserp
 */
@Data
@TableName("shipment")
public class Shipment {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long orderId;
    private String carrier;
    private String trackingNo;

    /** kg，保留3位 */
    private BigDecimal weight;

    private BigDecimal shipCost;
    private BigDecimal packCost;
    private LocalDateTime shippedAt;
}
