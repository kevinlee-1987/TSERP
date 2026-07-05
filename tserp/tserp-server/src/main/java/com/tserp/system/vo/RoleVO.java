package com.tserp.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.AllArgsConstructor;
import lombok.Data;

import java.util.List;

/**
 * 角色及其按钮级权限码（供用户/角色管理页展示与分配）
 *
 * @author tserp
 */
@Data
@AllArgsConstructor
@Schema(description = "角色")
public class RoleVO {

    private String code;
    private String label;
    private List<String> perms;
}
