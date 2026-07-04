package com.tserp.api.dto.purchase;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * 供应商/收书渠道
 *
 * @author tserp
 */
@Data
@Schema(description = "供应商")
public class SupplierDTO {

    @Schema(description = "为空新增，非空更新")
    private Long id;

    @NotBlank(message = "名称不能为空")
    private String name;

    private String contact;
    private String remark;
}
