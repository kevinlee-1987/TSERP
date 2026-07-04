package com.tserp.api.dto.wms;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 库区
 *
 * @author tserp
 */
@Data
@Schema(description = "库区")
public class StorageAreaDTO {

    private Long id;

    @NotBlank(message = "库区编码不能为空")
    @Schema(example = "A01")
    private String code;

    private String name;

    @Schema(description = "SHELF上架/TEMP暂存/AFTER_SALE售后/SCRAP报废", example = "SHELF")
    private String type = "SHELF";
}
