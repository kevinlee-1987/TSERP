package com.tserp.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 用户展示对象（不含 passwordHash）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "用户信息")
public class SysUserVO {

    private Long id;
    private String username;
    private String realName;
    private List<String> roleCodes;
    private Integer enabled;
    private LocalDateTime createdAt;
}
