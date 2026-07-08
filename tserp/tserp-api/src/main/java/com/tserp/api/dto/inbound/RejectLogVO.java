package com.tserp.api.dto.inbound;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分拣打回/报废台账行（Admin）。
 *
 * @author tserp
 */
@Data
@Schema(description = "打回/报废台账")
public class RejectLogVO {

    private Long id;
    private String isbn13;
    private String title;
    private String grade;
    @Schema(description = "REJECT 打回 / SCRAP 报废")
    private String decision;
    @Schema(description = "缺陷标签(JSON)，作原因")
    private String defectTags;
    private Long batchId;
    private Long operatorId;
    private String operatorName;
    private LocalDateTime createdAt;
}
