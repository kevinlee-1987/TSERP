package com.tserp.api.dto.wave;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 拣货波次视图
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "拣货波次")
public class WaveVO {

    private Long id;
    private String waveNo;
    private Long pickerId;

    @Schema(description = "CREATED/PICKING/DONE")
    private String status;

    private Long totalTasks;
    private Long pickedTasks;
    private Long lackTasks;
    private LocalDateTime createdAt;
}
