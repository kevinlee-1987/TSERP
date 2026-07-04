package com.tserp.api.dto.wave;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 拣货任务视图（PDA 按 seq 逐条领取）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "拣货任务")
public class PickTaskVO {

    private Long id;
    private Long waveId;
    private Integer seq;
    private String locationCode;
    private String title;
    private String conditionGrade;

    @Schema(description = "完整图书码（核对用）")
    private String itemCode;

    @Schema(description = "码后6位（PDA 大字显示）")
    private String itemCodeSuffix;

    @Schema(description = "PENDING/PICKED/LACK")
    private String status;

    @Schema(description = "波次剩余待拣数")
    private Long remaining;
}
