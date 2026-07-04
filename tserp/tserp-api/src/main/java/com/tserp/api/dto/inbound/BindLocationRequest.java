package com.tserp.api.dto.inbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * PDA 上架绑库位请求
 *
 * @author tserp
 */
@Data
@Schema(description = "PDA 绑库位请求")
public class BindLocationRequest {

    @NotBlank(message = "requestId 不能为空")
    private String requestId;

    @NotBlank(message = "图书码不能为空")
    private String itemCode;

    @NotBlank(message = "库位码不能为空")
    private String locationCode;
}
