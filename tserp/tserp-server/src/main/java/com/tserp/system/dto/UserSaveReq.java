package com.tserp.system.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.Data;

import java.util.List;

/**
 * 新建用户请求
 *
 * @author tserp
 */
@Data
@Schema(description = "新建用户请求")
public class UserSaveReq {

    @NotBlank
    @Schema(description = "用户名（唯一）")
    private String username;

    @NotBlank
    @Schema(description = "初始密码")
    private String password;

    @Schema(description = "姓名")
    private String realName;

    @Schema(description = "角色码列表：ADMIN/SORTER/PICKER/LISTER/FINANCE")
    private List<String> roleCodes;

    @Schema(description = "是否启用，默认启用")
    private Boolean enabled;
}
