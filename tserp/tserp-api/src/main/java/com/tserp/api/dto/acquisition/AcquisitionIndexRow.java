package com.tserp.api.dto.acquisition;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收书离线评估索引行（A4）：PDA 拉到本地，扫码离线出「收/不收 + 建议收购价」。
 * 只发原料（价格/库存/黑名单），判定公式在 PDA 端按 PricingEngine 移植计算（品相现场选）。
 *
 * @author tserp
 */
@Data
@Schema(description = "收书离线评估索引行")
public class AcquisitionIndexRow {

    private String isbn13;
    private String title;
    /** 孔网中位价（最新快照） */
    private BigDecimal medianPrice;
    /** 孔网在售数量（稀缺判定用） */
    private Integer onSaleCount;
    /** 在库同书数量（防重复囤大众书） */
    private Integer inStock;
    /** 是否黑名单书目 */
    private Boolean blacklist;
    /** 原定价（稀缺判定用） */
    private BigDecimal origPrice;
    /** 最新快照时间（增量同步游标） */
    private LocalDateTime capturedAt;
    /** 快照时间的 epoch 毫秒（PDA 增量游标，避免端上解析日期） */
    private Long capturedAtMillis;
}
