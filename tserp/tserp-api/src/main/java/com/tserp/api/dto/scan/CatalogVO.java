package com.tserp.api.dto.scan;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 书目信息（scan 返回 / 书目管理共用）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "书目信息")
public class CatalogVO {

    private Long id;
    private String isbn13;
    private String title;
    private String subtitle;
    private String author;
    private String translator;
    private String publisher;
    private String edition;
    private String impression;
    private Integer pubYear;
    private String format;
    private String binding;
    private Integer pages;
    @Schema(description = "原定价")
    private BigDecimal origPrice;
    private String coverUrl;
    private String summary;
    @Schema(description = "来源: kongfz/juhe/manual/ai")
    private String source;
    @Schema(description = "状态: normal/pending/blacklist")
    private String status;

    // ---- 孔网在售价快照（最新一条）----
    @Schema(description = "孔网最低价")
    private BigDecimal priceMin;
    @Schema(description = "孔网中位价")
    private BigDecimal priceMedian;
    @Schema(description = "孔网最高价")
    private BigDecimal priceMax;
    @Schema(description = "孔网在售家数")
    private Integer onSaleCount;
    @Schema(description = "价格采集时间")
    private LocalDateTime pricedAt;
}
