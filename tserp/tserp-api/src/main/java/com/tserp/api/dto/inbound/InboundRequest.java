package com.tserp.api.dto.inbound;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * PDA 入库请求（03 文档 5.1）
 *
 * @author tserp
 */
@Data
@Schema(description = "PDA 入库请求")
public class InboundRequest {

    @NotBlank(message = "requestId 不能为空")
    @Schema(description = "幂等ID(UUID)，离线重放时原样携带")
    private String requestId;

    @NotBlank(message = "ISBN 不能为空")
    private String isbn13;

    @NotBlank(message = "品相不能为空")
    @Schema(description = "NEW/P10/P9/P8/P7/P6")
    private String conditionGrade;

    @Schema(description = "缺陷标签", example = "[\"笔记\",\"水渍\"]")
    private List<String> defectTags;

    @Schema(description = "收书批次ID")
    private Long batchId;

    @Schema(description = "分拣决策", allowableValues = {"IN", "REJECT", "SCRAP"})
    private String decision = "IN";

    @Schema(description = "离线盲收时 PDA 用预取号段生成的条码；在线入库留空由服务端生成")
    private String presetItemCode;
}
