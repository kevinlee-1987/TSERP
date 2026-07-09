package com.tserp.system.controller;

import cn.dev33.satoken.annotation.SaCheckPermission;
import cn.dev33.satoken.annotation.SaCheckRole;
import cn.dev33.satoken.stp.StpUtil;
import com.tserp.api.dto.PageVO;
import com.tserp.common.result.Result;
import com.tserp.system.dto.UserSaveReq;
import com.tserp.system.dto.UserUpdateReq;
import com.tserp.system.security.RolePermissions;
import com.tserp.system.service.SysUserAdminService;
import com.tserp.system.vo.RoleVO;
import com.tserp.system.vo.SysUserVO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

/**
 * 用户/角色管理（03 文档 A2 system 清单项）。整类仅 ADMIN 可访问，
 * 写操作再叠加按钮级 @SaCheckPermission（ADMIN 通配 * 自动放行）。
 *
 * @author tserp
 */
@Tag(name = "Admin-用户管理")
@RestController
@RequestMapping("/api/admin/system/user")
@RequiredArgsConstructor
@SaCheckRole("ADMIN")
public class AdminUserController {

    private final SysUserAdminService userService;

    @Operation(summary = "用户分页", description = "keyword 匹配用户名/姓名")
    @GetMapping("/page")
    public Result<PageVO<SysUserVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String keyword) {
        return Result.ok(userService.page(current, size, keyword));
    }

    @Operation(summary = "角色清单", description = "含各角色按钮级权限码，供分配与展示")
    @GetMapping("/roles")
    public Result<List<RoleVO>> roles() {
        return Result.ok(userService.roles());
    }

    @Operation(summary = "新建用户")
    @SaCheckPermission(RolePermissions.USER_ADD)
    @PostMapping
    public Result<Long> create(@Valid @RequestBody UserSaveReq req) {
        return Result.ok(userService.create(req));
    }

    @Operation(summary = "更新用户", description = "改姓名/角色/启用；禁用/降权自身或末位管理员会被拦截")
    @SaCheckPermission(RolePermissions.USER_EDIT)
    @PutMapping("/{id}")
    public Result<Void> update(@PathVariable Long id, @RequestBody UserUpdateReq req) {
        userService.update(id, req, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }

    @Operation(summary = "重置密码")
    @SaCheckPermission(RolePermissions.USER_RESET_PWD)
    @PostMapping("/{id}/reset-pwd")
    public Result<Void> resetPwd(@PathVariable Long id, @RequestBody Map<String, String> body) {
        userService.resetPassword(id, body.get("password"));
        return Result.ok();
    }

    @Operation(summary = "删除用户", description = "不能删除自身或末位管理员")
    @SaCheckPermission(RolePermissions.USER_DELETE)
    @DeleteMapping("/{id}")
    public Result<Void> delete(@PathVariable Long id) {
        userService.delete(id, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }
}
