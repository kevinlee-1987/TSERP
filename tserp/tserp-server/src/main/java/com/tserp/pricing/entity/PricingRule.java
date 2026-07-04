package com.tserp.pricing.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 定价规则。scope 优先级: isbn > category > global（category 需书目分类字段，暂未启用）
 *
 * @author tserp
 */
@Data
@TableName("pricing_rule")
public class PricingRule {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** global/category/isbn */
    private String scope;

    /** isbn 时为 isbn13；category 时为类目码 */
    private String scopeValue;

    /** JSON: {"NEW":1.2,"P9":1.0,...} */
    private String gradeFactors;

    private BigDecimal buyFactor;
    private BigDecimal floorPrice;

    /** JSON: [{"ageDays":60,"discount":0.9},...]（滞销降价 T5.4） */
    private String markdownPolicy;

    private Integer rareOnsaleThreshold;
    private Integer enabled;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
