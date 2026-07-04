package com.tserp.api.dto.scan;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * PDA 扫码请求（03 文档 5.1）
 *
 * @author tserp
 */
@Data
@Schema(description = "PDA 扫码请求")
public class ScanRequest {

    @NotBlank(message = "条码不能为空")
    @Schema(description = "ISBN-13/ISBN-10 或图书实例码", example = "9787020002207")
    private String code;

    @Schema(description = "条码类型", example = "ISBN", allowableValues = {"ISBN", "ITEM"})
    private String type = "ISBN";
}
