package com.tserp.wms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 图书实例（一书一码）★库存最小单位
 *
 * @author tserp
 */
@Data
@TableName("book_item")
public class BookItem {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String itemCode;
    private String isbn13;
    private Long purchaseBatchId;

    /** NEW/P10/P9/P8/P7/P6 */
    private String conditionGrade;

    /** JSON 数组字符串，如 ["笔记","水渍"] */
    private String defectTags;

    private BigDecimal costAllocated;
    private BigDecimal refPrice;
    private BigDecimal listPrice;

    /** INBOUND/IN_STOCK/LOCKED/SOLD/RETURN_CHECK/SCRAP */
    private String status;

    private Long locationId;
    private Long sorterId;
    private LocalDateTime inboundAt;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
