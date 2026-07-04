package com.tserp.product.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 平台商品链接（★主模型=AGGR 聚合：ISBN+品相 一链接多库存；高价书 SINGLE 单册）
 *
 * @author tserp
 */
@Data
@TableName("listing")
public class Listing {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** AGGR/SINGLE */
    private String mode;

    private String isbn13;
    private String conditionGrade;

    /** 仅 SINGLE 模式必填 */
    private Long bookItemId;

    private String channel;
    private Long shopId;
    private String channelItemId;

    private String title;
    private BigDecimal price;

    /** JSON 数组 */
    private String images;

    /** AGGR=同步到平台的可售数；SINGLE 恒 1/0 */
    private Integer qty;

    /** DRAFT/PENDING/ON_SALE/SOLD_OUT/OFF_SHELF/FAILED */
    private String status;

    private String failReason;
    private LocalDateTime syncedAt;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
