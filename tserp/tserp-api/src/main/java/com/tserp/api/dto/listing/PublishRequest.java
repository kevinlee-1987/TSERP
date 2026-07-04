package com.tserp.api.dto.listing;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 发布上架请求（03 文档 5.2）
 *
 * @author tserp
 */
@Data
@Schema(description = "发布上架请求")
public class PublishRequest {

    @NotNull
    @Schema(description = "AGGR 聚合(默认) / SINGLE 单册(高价书)", allowableValues = {"AGGR", "SINGLE"})
    private String mode = "AGGR";

    @Schema(description = "AGGR 模式: ISBN")
    private String isbn13;

    @Schema(description = "AGGR 模式: 品相码")
    private String conditionGrade;

    @Schema(description = "SINGLE 模式: 图书实例ID")
    private Long bookItemId;

    @NotEmpty(message = "至少选择一个渠道")
    @Schema(description = "渠道列表", example = "[\"KONGFZ\",\"PDD\"]")
    private List<String> channels;

    @Schema(description = "售价；缺省取册参考价")
    private BigDecimal price;

    @Schema(description = "标题模板，占位符 {title}/{author}/{grade}/{isbn}；缺省用默认模板")
    private String titleTemplate;
}
