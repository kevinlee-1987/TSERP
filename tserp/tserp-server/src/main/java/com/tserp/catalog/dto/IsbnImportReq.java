package com.tserp.catalog.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * ISBN 批量导入请求（前端分块提交，一块一批）。
 *
 * @author tserp
 */
@Data
@Schema(description = "ISBN 批量导入")
public class IsbnImportReq {

    private List<Item> items;

    @Data
    @Schema(description = "导入条目；仅 isbn13 必填，其余可空(后续 Juhe/AI/扫码补全)")
    public static class Item {
        private String isbn13;
        private String title;
        private String author;
        private String publisher;
        private Integer pubYear;
    }
}
