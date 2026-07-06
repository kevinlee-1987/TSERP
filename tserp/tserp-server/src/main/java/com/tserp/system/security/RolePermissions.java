package com.tserp.system.security;

import com.tserp.api.enums.RoleCode;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 角色 → 按钮级权限码注册表。
 * <p>
 * 权限码约定 {@code module:resource:action}，供 Sa-Token {@code @SaCheckPermission} 与前端 v-perm 指令共用。
 * ADMIN 拥有通配 {@code *}（Sa-Token 通配匹配放行一切）。
 * <p>
 * TODO(BIZ): SORTER/PICKER/LISTER/FINANCE 的 Web 端按钮级权限矩阵属业务规则，待 Kevin 确认后填充。
 * 当前只放行 ADMIN；其余角色 Web 端按钮级权限为空——不影响尚未加 v-perm 的既有页面操作，
 * 也不影响 PDA（PDA 走各自接口的角色校验）。
 *
 * @author tserp
 */
public final class RolePermissions {

    /** 通配权限码，等价拥有全部权限 */
    public static final String WILDCARD = "*";

    // ---- 用户管理按钮级权限码（与前端 v-perm 字符串保持一致）----
    public static final String USER_ADD = "system:user:add";
    public static final String USER_EDIT = "system:user:edit";
    public static final String USER_DELETE = "system:user:delete";
    public static final String USER_RESET_PWD = "system:user:resetPwd";

    private static final Map<RoleCode, List<String>> ROLE_PERMS = new EnumMap<>(RoleCode.class);

    static {
        ROLE_PERMS.put(RoleCode.ADMIN, List.of(WILDCARD));
        ROLE_PERMS.put(RoleCode.SORTER, List.of());
        ROLE_PERMS.put(RoleCode.PICKER, List.of());
        ROLE_PERMS.put(RoleCode.LISTER, List.of());
        ROLE_PERMS.put(RoleCode.FINANCE, List.of());
    }

    private RolePermissions() {
    }

    /**
     * 角色码集合 → 去重后的权限码列表。任一角色含通配则直接返回通配。
     */
    public static List<String> resolve(Collection<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return List.of();
        }
        Set<String> perms = new LinkedHashSet<>();
        for (String code : roleCodes) {
            RoleCode role = parse(code);
            if (role == null) {
                continue;
            }
            List<String> mapped = ROLE_PERMS.getOrDefault(role, List.of());
            if (mapped.contains(WILDCARD)) {
                return List.of(WILDCARD);
            }
            perms.addAll(mapped);
        }
        return new ArrayList<>(perms);
    }

    /** 单角色权限码（供角色权限展示） */
    public static List<String> of(RoleCode role) {
        return ROLE_PERMS.getOrDefault(role, List.of());
    }

    private static RoleCode parse(String code) {
        if (code == null) {
            return null;
        }
        try {
            return RoleCode.valueOf(code.trim());
        } catch (IllegalArgumentException e) {
            return null;
        }
    }
}
