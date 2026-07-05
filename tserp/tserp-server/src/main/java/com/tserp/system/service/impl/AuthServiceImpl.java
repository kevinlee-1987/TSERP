package com.tserp.system.service.impl;

import cn.dev33.satoken.stp.StpUtil;
import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.crypto.digest.BCrypt;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.dto.auth.LoginRequest;
import com.tserp.api.dto.auth.LoginVO;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.system.entity.SysUser;
import com.tserp.system.mapper.SysUserMapper;
import com.tserp.system.security.RolePermissions;
import com.tserp.system.service.AuthService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {

    private final SysUserMapper sysUserMapper;

    @Override
    public LoginVO login(LoginRequest req, String device) {
        SysUser user = sysUserMapper.selectOne(
                Wrappers.<SysUser>lambdaQuery().eq(SysUser::getUsername, req.getUsername()));
        if (user == null || !BCrypt.checkpw(req.getPassword(), user.getPasswordHash())) {
            throw new BizException(ErrorCode.LOGIN_FAILED);
        }
        if (user.getEnabled() == null || user.getEnabled() != 1) {
            throw new BizException(ErrorCode.USER_DISABLED);
        }
        StpUtil.login(user.getId(), device);
        return buildVO(user, StpUtil.getTokenValue());
    }

    @Override
    public LoginVO currentUser() {
        SysUser user = sysUserMapper.selectById(StpUtil.getLoginIdAsLong());
        if (user == null) {
            throw new BizException(ErrorCode.UNAUTHORIZED);
        }
        return buildVO(user, StpUtil.getTokenValue());
    }

    @Override
    public void logout() {
        StpUtil.logout();
    }

    private LoginVO buildVO(SysUser user, String token) {
        List<String> roles = CharSequenceUtil.isBlank(user.getRoleCodes())
                ? List.of()
                : List.of(user.getRoleCodes().split(","));
        return LoginVO.builder()
                .token(token)
                .userId(user.getId())
                .username(user.getUsername())
                .realName(user.getRealName())
                .roles(roles)
                .perms(RolePermissions.resolve(roles))
                .build();
    }
}
