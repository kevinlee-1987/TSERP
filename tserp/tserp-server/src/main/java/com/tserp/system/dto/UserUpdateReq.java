package com.tserp.system.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.util.List;

/**
 * 更新用户请求（不改用户名/密码；改密走 reset-pwd）
 *
 * @author tserp
 */
@Data
@Schema(description = "更新用户请求")
public class UserUpdateReq {

    @Schema(description = "姓名")
    private String realName;

    @Schema(description = "角色码列表")
    private List<String> roleCodes;

    @Schema(description = "是否启用")
    private Boolean enabled;
}
