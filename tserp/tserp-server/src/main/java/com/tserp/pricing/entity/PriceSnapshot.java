package com.tserp.pricing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 孔网价格快照（历史数据资产，只增不改）
 *
 * @author tserp
 */
@Data
@TableName("price_snapshot")
public class PriceSnapshot {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String isbn13;
    private BigDecimal minPrice;
    private BigDecimal medianPrice;
    private BigDecimal maxPrice;
    private Integer onSaleCount;

    /** kongfz(爬虫)/third(第三方API)/mock */
    private String source;

    private LocalDateTime capturedAt;
}
