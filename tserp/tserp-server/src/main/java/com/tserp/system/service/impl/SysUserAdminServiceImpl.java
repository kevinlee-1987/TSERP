package com.tserp.system.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.enums.RoleCode;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.system.dto.UserSaveReq;
import com.tserp.system.dto.UserUpdateReq;
import com.tserp.system.entity.SysUser;
import com.tserp.system.mapper.SysUserMapper;
import com.tserp.system.security.RolePermissions;
import com.tserp.system.service.SysUserAdminService;
import com.tserp.system.vo.RoleVO;
import com.tserp.system.vo.SysUserVO;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class SysUserAdminServiceImpl implements SysUserAdminService {

    private final SysUserMapper sysUserMapper;

    @Override
    public PageVO<SysUserVO> page(long current, long size, String keyword) {
        Page<SysUser> page = sysUserMapper.selectPage(new Page<>(current, size),
                Wrappers.<SysUser>lambdaQuery()
                        .and(CharSequenceUtil.isNotBlank(keyword), w -> w
                                .like(SysUser::getUsername, keyword)
                                .or().like(SysUser::getRealName, keyword))
                        .orderByDesc(SysUser::getId));
        List<SysUserVO> records = page.getRecords().stream().map(this::toVO).toList();
        return new PageVO<>(records, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<RoleVO> roles() {
        return Arrays.stream(RoleCode.values())
                .map(r -> new RoleVO(r.name(), r.getLabel(), RolePermissions.of(r)))
                .toList();
    }

    @Override
    public Long create(UserSaveReq req) {
        Long exists = sysUserMapper.selectCount(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, req.getUsername()));
        if (exists != null && exists > 0) {
            throw new BizException(ErrorCode.USERNAME_EXISTS);
        }
        SysUser user = new SysUser();
        user.setUsername(req.getUsername());
        user.setPasswordHash(BCrypt.hashpw(req.getPassword()));
        user.setRealName(req.getRealName());
        user.setRoleCodes(normalizeRoles(req.getRoleCodes()));
        user.setEnabled(Boolean.FALSE.equals(req.getEnabled()) ? 0 : 1);
        sysUserMapper.insert(user);
        return user.getId();
    }

    @Override
    @Transactional
    public void update(Long id, UserUpdateReq req, Long operatorId) {
        SysUser user = requireUser(id);

        boolean willEnable = req.getEnabled() != null ? req.getEnabled() : isEnabled(user);
        String newRoles = req.getRoleCodes() != null ? normalizeRoles(req.getRoleCodes()) : user.getRoleCodes();

        if (id.equals(operatorId) && !willEnable) {
            throw new BizException(ErrorCode.CANNOT_OPERATE_SELF);
        }
        // 若该用户当前是启用管理员，而本次变更后不再是启用管理员，需保证系统仍有其他启用管理员
        boolean wasActiveAdmin = isEnabled(user) && hasAdmin(user.getRoleCodes());
        boolean willBeActiveAdmin = willEnable && hasAdmin(newRoles);
        if (wasActiveAdmin && !willBeActiveAdmin && enabledAdminCount(id) == 0) {
            throw new BizException(ErrorCode.LAST_ADMIN);
        }

        user.setRealName(req.getRealName());
        user.setRoleCodes(newRoles);
        user.setEnabled(willEnable ? 1 : 0);
        sysUserMapper.updateById(user);
    }

    @Override
    public void resetPassword(Long id, String newPassword) {
        if (CharSequenceUtil.isBlank(newPassword)) {
            throw new BizException(ErrorCode.PARAM_ERROR);
        }
        SysUser user = requireUser(id);
        user.setPasswordHash(BCrypt.hashpw(newPassword));
        sysUserMapper.updateById(user);
    }

    @Override
    @Transactional
    public void delete(Long id, Long operatorId) {
        if (id.equals(operatorId)) {
            throw new BizException(ErrorCode.CANNOT_OPERATE_SELF);
        }
        SysUser user = requireUser(id);
        if (isEnabled(user) && hasAdmin(user.getRoleCodes()) && enabledAdminCount(id) == 0) {
            throw new BizException(ErrorCode.LAST_ADMIN);
        }
        sysUserMapper.deleteById(id);
    }

    // ---- helpers ----

    private SysUser requireUser(Long id) {
        SysUser user = sysUserMapper.selectById(id);
        if (user == null) {
            throw new BizException(ErrorCode.NOT_FOUND);
        }
        return user;
    }

    private SysUserVO toVO(SysUser u) {
        return SysUserVO.builder()
                .id(u.getId())
                .username(u.getUsername())
                .realName(u.getRealName())
                .roleCodes(splitRoles(u.getRoleCodes()))
                .enabled(u.getEnabled())
                .createdAt(u.getCreatedAt())
                .build();
    }

    private static boolean isEnabled(SysUser u) {
        return u.getEnabled() != null && u.getEnabled() == 1;
    }

    private static boolean hasAdmin(String roleCodes) {
        return splitRoles(roleCodes).contains(RoleCode.ADMIN.name());
    }

    private static List<String> splitRoles(String roleCodes) {
        if (CharSequenceUtil.isBlank(roleCodes)) {
            return List.of();
        }
        return Arrays.stream(roleCodes.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
    }

    /** 校验并去重角色码，非法码值直接拒绝 */
    private static String normalizeRoles(List<String> roleCodes) {
        if (roleCodes == null || roleCodes.isEmpty()) {
            return "";
        }
        List<String> valid = new ArrayList<>();
        for (String code : roleCodes) {
            if (CharSequenceUtil.isBlank(code)) {
                continue;
            }
            String trimmed = code.trim();
            try {
                RoleCode.valueOf(trimmed);
            } catch (IllegalArgumentException e) {
                throw new BizException(ErrorCode.PARAM_ERROR);
            }
            if (!valid.contains(trimmed)) {
                valid.add(trimmed);
            }
        }
        return String.join(",", valid);
    }

    /** 统计除 excludeId 外仍启用的管理员数 */
    private long enabledAdminCount(Long excludeId) {
        return sysUserMapper.selectList(
                        Wrappers.<SysUser>lambdaQuery()
                                .eq(SysUser::getEnabled, 1)
                                .like(SysUser::getRoleCodes, RoleCode.ADMIN.name()))
                .stream()
                .filter(u -> excludeId == null || !u.getId().equals(excludeId))
                .filter(u -> hasAdmin(u.getRoleCodes()))
                .count();
    }
}
