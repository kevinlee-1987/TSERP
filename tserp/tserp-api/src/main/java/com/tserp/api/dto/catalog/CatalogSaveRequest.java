package com.tserp.api.dto.catalog;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;

/**
 * 书目新增/编辑请求（人工建档回填走此接口）
 *
 * @author tserp
 */
@Data
@Schema(description = "书目保存请求")
public class CatalogSaveRequest {

    @Schema(description = "为空新增，非空更新")
    private Long id;

    @NotBlank(message = "ISBN 不能为空")
    private String isbn13;

    @NotBlank(message = "书名不能为空")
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
    private BigDecimal origPrice;
    private String coverUrl;
    private String summary;

    @Schema(description = "简介是否采用 AI 生成草稿（人工确认后保存，书目标记 source=ai）")
    private Boolean summaryFromAi = false;
}
