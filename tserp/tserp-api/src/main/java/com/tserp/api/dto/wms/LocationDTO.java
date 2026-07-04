package com.tserp.api.dto.wms;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

/**
 * 库位（区-架-层 编码，条码化）
 *
 * @author tserp
 */
@Data
@Schema(description = "库位")
public class LocationDTO {

    private Long id;

    @NotBlank(message = "库位编码不能为空")
    @Schema(example = "A01-03-05")
    private String code;

    @NotNull(message = "所属库区不能为空")
    private Long areaId;

    @Schema(description = "容量(册)")
    private Integer capacity = 50;

    @Schema(description = "当前在位册数（查询时返回）")
    private Long itemCount;
}
