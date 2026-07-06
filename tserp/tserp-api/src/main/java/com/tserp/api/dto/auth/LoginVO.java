package com.tserp.api.dto.auth;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.util.List;

/**
 * 登录结果
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "登录结果")
public class LoginVO {

    @Schema(description = "会话 token，后续请求放请求头 tserp-token")
    private String token;

    @Schema(description = "用户ID")
    private Long userId;

    @Schema(description = "用户名")
    private String username;

    @Schema(description = "姓名")
    private String realName;

    @Schema(description = "角色码列表")
    private List<String> roles;

    @Schema(description = "按钮级权限码列表；ADMIN 为通配 [\"*\"]")
    private List<String> perms;
}
