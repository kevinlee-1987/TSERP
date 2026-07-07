package com.tserp.pricing.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 浏览器插件回填的某 ISBN 孔网在售价格（T1.2b）。
 *
 * @author tserp
 */
@Data
@Schema(description = "爬虫价格回填")
public class SpiderReportReq {

    @NotBlank
    private String isbn13;

    @Schema(description = "当页在售价格列表（元）")
    private List<BigDecimal> prices;

    @Schema(description = "在售家数；为空用 prices 数量兜底")
    private Integer onSaleCount;

    // ---- 顺带回填的书目元数据（全部可空，用于补全 book_catalog；fill-if-blank） ----

    @Schema(description = "书名")
    private String title;
    @Schema(description = "作者")
    private String author;
    @Schema(description = "出版社")
    private String publisher;
    @Schema(description = "出版时间原文，如 2010-01 / 2010年1月（服务端抽取年份）")
    private String pubDate;
    @Schema(description = "装帧")
    private String binding;
    @Schema(description = "开本")
    private String format;
    @Schema(description = "页数")
    private Integer pages;
    @Schema(description = "定价（元）")
    private BigDecimal origPrice;
    @Schema(description = "封面图 URL（孔网）；服务端下载重托管，作参考图/AGGR 主图")
    private String coverUrl;
}
