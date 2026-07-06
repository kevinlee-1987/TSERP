package com.tserp.api.dto.acquisition;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import lombok.Data;

import java.util.List;

/**
 * 收书台账批量上传（A4）：PDA 联网后把离线队列一批扫码记录上传。
 *
 * @author tserp
 */
@Data
@Schema(description = "收书台账批量上传")
public class AcquisitionLogReq {

    @NotEmpty
    @Valid
    private List<AcquisitionScanItem> items;
}
