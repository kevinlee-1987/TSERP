package com.tserp.system.config;

import cn.dev33.satoken.stp.StpInterface;
import cn.hutool.core.text.CharSequenceUtil;
import com.tserp.system.entity.SysUser;
import com.tserp.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

/**
 * Sa-Token 角色数据源：从 sys_user.role_codes（逗号分隔）读取，
 * 支撑 @SaCheckRole 注解鉴权
 *
 * @author tserp
 */
@Component
@RequiredArgsConstructor
public class StpInterfaceImpl implements StpInterface {

    private final SysUserMapper sysUserMapper;

    @Override
    public List<String> getRoleList(Object loginId, String loginType) {
        SysUser user = sysUserMapper.selectById(Long.valueOf(loginId.toString()));
        if (user == null || CharSequenceUtil.isBlank(user.getRoleCodes())) {
            return List.of();
        }
        return List.of(user.getRoleCodes().split(","));
    }

    @Override
    public List<String> getPermissionList(Object loginId, String loginType) {
        // 细粒度按钮级权限 T5.5 实现，当前仅角色级
        return List.of();
    }
}
