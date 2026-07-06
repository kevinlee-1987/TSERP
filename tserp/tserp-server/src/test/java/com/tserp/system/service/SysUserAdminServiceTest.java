package com.tserp.system.service;

import cn.hutool.crypto.digest.BCrypt;
import com.tserp.api.enums.RoleCode;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.system.dto.UserSaveReq;
import com.tserp.system.dto.UserUpdateReq;
import com.tserp.system.entity.SysUser;
import com.tserp.system.mapper.SysUserMapper;
import com.tserp.system.security.RolePermissions;
import com.tserp.system.service.impl.SysUserAdminServiceImpl;
import com.tserp.system.vo.RoleVO;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 用户/角色管理：CRUD + 末位管理员保护 + 禁止操作自身 + 权限码映射
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class SysUserAdminServiceTest {

    @Mock
    private SysUserMapper sysUserMapper;

    private SysUserAdminServiceImpl service() {
        return new SysUserAdminServiceImpl(sysUserMapper);
    }

    private SysUser user(long id, String roleCodes, int enabled) {
        SysUser u = new SysUser();
        u.setId(id);
        u.setUsername("u" + id);
        u.setRoleCodes(roleCodes);
        u.setEnabled(enabled);
        return u;
    }

    // ---- create ----

    @Test
    @DisplayName("新建用户: 密码 BCrypt 入库(非明文), 角色去重逗号拼接")
    void createHashesPasswordAndJoinsRoles() {
        when(sysUserMapper.selectCount(any())).thenReturn(0L);
        UserSaveReq req = new UserSaveReq();
        req.setUsername("alice");
        req.setPassword("secret123");
        req.setRealName("爱丽丝");
        req.setRoleCodes(List.of("SORTER", "SORTER", "PICKER"));

        service().create(req);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(sysUserMapper).insert(captor.capture());
        SysUser saved = captor.getValue();
        assertNotEquals("secret123", saved.getPasswordHash());
        assertTrue(BCrypt.checkpw("secret123", saved.getPasswordHash()));
        assertEquals("SORTER,PICKER", saved.getRoleCodes());
        assertEquals(1, saved.getEnabled());
    }

    @Test
    @DisplayName("新建用户: 用户名重复 → USERNAME_EXISTS")
    void createRejectsDuplicateUsername() {
        when(sysUserMapper.selectCount(any())).thenReturn(1L);
        UserSaveReq req = new UserSaveReq();
        req.setUsername("admin");
        req.setPassword("x");

        BizException ex = assertThrows(BizException.class, () -> service().create(req));
        assertEquals(ErrorCode.USERNAME_EXISTS.getCode(), ex.getCode());
        verify(sysUserMapper, never()).insert(any(SysUser.class));
    }

    @Test
    @DisplayName("新建用户: 非法角色码 → PARAM_ERROR")
    void createRejectsInvalidRole() {
        when(sysUserMapper.selectCount(any())).thenReturn(0L);
        UserSaveReq req = new UserSaveReq();
        req.setUsername("bob");
        req.setPassword("x");
        req.setRoleCodes(List.of("SUPERUSER"));

        BizException ex = assertThrows(BizException.class, () -> service().create(req));
        assertEquals(ErrorCode.PARAM_ERROR.getCode(), ex.getCode());
    }

    // ---- update ----

    @Test
    @DisplayName("更新: 禁用自身 → CANNOT_OPERATE_SELF")
    void updateCannotDisableSelf() {
        when(sysUserMapper.selectById(1L)).thenReturn(user(1L, "ADMIN", 1));
        UserUpdateReq req = new UserUpdateReq();
        req.setEnabled(false);

        BizException ex = assertThrows(BizException.class, () -> service().update(1L, req, 1L));
        assertEquals(ErrorCode.CANNOT_OPERATE_SELF.getCode(), ex.getCode());
        verify(sysUserMapper, never()).updateById(any(SysUser.class));
    }

    @Test
    @DisplayName("更新: 摘除末位管理员角色 → LAST_ADMIN")
    void updateProtectsLastAdmin() {
        when(sysUserMapper.selectById(2L)).thenReturn(user(2L, "ADMIN", 1));
        // 系统中启用管理员仅此一人
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(2L, "ADMIN", 1)));
        UserUpdateReq req = new UserUpdateReq();
        req.setRoleCodes(List.of("SORTER"));

        BizException ex = assertThrows(BizException.class, () -> service().update(2L, req, 1L));
        assertEquals(ErrorCode.LAST_ADMIN.getCode(), ex.getCode());
    }

    @Test
    @DisplayName("更新: 尚有其他管理员时可降权该管理员")
    void updateAllowsWhenOtherAdminExists() {
        when(sysUserMapper.selectById(2L)).thenReturn(user(2L, "ADMIN", 1));
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(2L, "ADMIN", 1), user(3L, "ADMIN", 1)));
        UserUpdateReq req = new UserUpdateReq();
        req.setRoleCodes(List.of("SORTER"));

        service().update(2L, req, 1L);

        ArgumentCaptor<SysUser> captor = ArgumentCaptor.forClass(SysUser.class);
        verify(sysUserMapper).updateById(captor.capture());
        assertEquals("SORTER", captor.getValue().getRoleCodes());
    }

    // ---- delete ----

    @Test
    @DisplayName("删除: 不能删除自身 → CANNOT_OPERATE_SELF")
    void deleteCannotDeleteSelf() {
        BizException ex = assertThrows(BizException.class, () -> service().delete(1L, 1L));
        assertEquals(ErrorCode.CANNOT_OPERATE_SELF.getCode(), ex.getCode());
        verify(sysUserMapper, never()).deleteById(any(Long.class));
    }

    @Test
    @DisplayName("删除: 末位管理员受保护 → LAST_ADMIN")
    void deleteProtectsLastAdmin() {
        when(sysUserMapper.selectById(2L)).thenReturn(user(2L, "ADMIN", 1));
        when(sysUserMapper.selectList(any())).thenReturn(List.of(user(2L, "ADMIN", 1)));

        BizException ex = assertThrows(BizException.class, () -> service().delete(2L, 1L));
        assertEquals(ErrorCode.LAST_ADMIN.getCode(), ex.getCode());
        verify(sysUserMapper, never()).deleteById(any(Long.class));
    }

    @Test
    @DisplayName("删除: 普通用户正常删除")
    void deleteNormalUser() {
        when(sysUserMapper.selectById(5L)).thenReturn(user(5L, "SORTER", 1));

        service().delete(5L, 1L);

        verify(sysUserMapper).deleteById(5L);
    }

    // ---- roles / 权限码映射 ----

    @Test
    @DisplayName("角色清单: 覆盖全部 RoleCode, ADMIN 含通配 *")
    void rolesCatalog() {
        List<RoleVO> roles = service().roles();
        assertEquals(RoleCode.values().length, roles.size());
        RoleVO admin = roles.stream().filter(r -> r.getCode().equals("ADMIN")).findFirst().orElseThrow();
        assertTrue(admin.getPerms().contains(RolePermissions.WILDCARD));
    }

    @Test
    @DisplayName("权限码映射: ADMIN→[*]; 混合角色含 ADMIN 即通配; 非法码忽略; 空→空")
    void resolvePermissions() {
        assertEquals(List.of("*"), RolePermissions.resolve(List.of("ADMIN")));
        assertEquals(List.of("*"), RolePermissions.resolve(List.of("SORTER", "ADMIN")));
        assertTrue(RolePermissions.resolve(List.of("SORTER")).isEmpty());
        assertTrue(RolePermissions.resolve(List.of("NOPE")).isEmpty());
        assertTrue(RolePermissions.resolve(List.of()).isEmpty());
    }
}
