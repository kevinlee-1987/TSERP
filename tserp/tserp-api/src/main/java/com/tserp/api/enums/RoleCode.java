package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 角色码，sys_user.role_codes 逗号分隔存储
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum RoleCode {

    ADMIN("管理员"),
    SORTER("分拣员"),
    PICKER("拣货员"),
    LISTER("上架专员"),
    FINANCE("财务");

    private final String label;
}
