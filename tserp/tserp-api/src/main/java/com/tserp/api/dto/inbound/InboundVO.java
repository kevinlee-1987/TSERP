package com.tserp.api.dto.inbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

/**
 * PDA 入库响应
 *
 * @author tserp
 */
@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "PDA 入库响应")
public class InboundVO {

    @Schema(description = "图书实例码（decision=IN 时返回）")
    private String itemCode;

    @Schema(description = "CPCL 打印指令文本，PDA 转蓝牙打印机")
    private String printPayload;

    @Schema(description = "按实选品相计算的参考售价")
    private BigDecimal refPrice;

    @Schema(description = "建议收购价")
    private BigDecimal buyPrice;
}
