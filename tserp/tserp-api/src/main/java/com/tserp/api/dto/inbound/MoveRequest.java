package com.tserp.api.dto.inbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

/**
 * PDA 移库请求
 *
 * @author tserp
 */
@Data
@Schema(description = "PDA 移库请求")
public class MoveRequest {

    @NotBlank(message = "requestId 不能为空")
    private String requestId;

    @NotBlank(message = "图书码不能为空")
    private String itemCode;

    @NotBlank(message = "目标库位码不能为空")
    private String toLocationCode;
}
