package com.tserp.api.dto.acquisition;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

/**
 * 收书台账上传结果（A4）。
 *
 * @author tserp
 */
@Data
@NoArgsConstructor
@AllArgsConstructor
@Schema(description = "收书台账上传结果")
public class AcquisitionLogResult {

    @Schema(description = "新入账数")
    private int created;

    @Schema(description = "重复跳过数（幂等）")
    private int skipped;
}
