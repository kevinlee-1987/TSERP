package com.tserp.api.dto.purchase;

import lombok.Data;

import java.math.BigDecimal;

/**
 * 批次孔网估值统计（按 book_item 聚合）。
 *
 * @author tserp
 */
@Data
public class BatchValueStat {

    private Long batchId;
    /** 该批次已入库册数（非报废） */
    private Integer itemCount;
    /** 孔网参考估值 = Σ book_item.ref_price（中位×品相系数） */
    private BigDecimal estValue;
}
