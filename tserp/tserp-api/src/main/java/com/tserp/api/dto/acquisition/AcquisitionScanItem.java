package com.tserp.api.dto.acquisition;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 单次收书扫码记录（A4）：PDA 现场产生，离线队列批量上传。requestId 唯一去重。
 *
 * @author tserp
 */
@Data
@Schema(description = "收书扫码记录")
public class AcquisitionScanItem {

    @Schema(description = "幂等键（每次扫码一个）")
    @NotBlank
    private String requestId;

    @NotBlank
    private String isbn13;

    @Schema(description = "现场品相 NEW/P10/P9/P8/P7/P6")
    private String grade;

    @Schema(description = "系统建议 BUY/REJECT/RARE/MANUAL")
    private String suggestion;

    @Schema(description = "系统建议收购价")
    private BigDecimal suggestBuyPrice;

    @Schema(description = "实际收购价（砍价后；不收为空）")
    private BigDecimal actualBuyPrice;

    @Schema(description = "收书员决定 TAKEN收/SKIPPED不收")
    @NotBlank
    private String decision;

    @Schema(description = "扫描时参考售价快照")
    private BigDecimal refPrice;

    @Schema(description = "扫描时孔网中位价快照")
    private BigDecimal medianPrice;

    private String device;

    @Schema(description = "现场扫描时间（设备本地）")
    private LocalDateTime scannedAt;
}
