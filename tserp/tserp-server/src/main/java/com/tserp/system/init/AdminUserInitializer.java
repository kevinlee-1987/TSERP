package com.tserp.system.init;

import cn.hutool.crypto.digest.BCrypt;
import com.tserp.api.enums.RoleCode;
import com.tserp.system.entity.SysUser;
import com.tserp.system.mapper.SysUserMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.ApplicationRunner;
import org.springframework.stereotype.Component;

/**
 * 首次启动初始化管理员账号（sys_user 为空时创建），密码可用环境变量 TSERP_ADMIN_INIT_PASSWORD 覆盖。
 * 用代码初始化而非 Flyway 种子 SQL，避免在迁移文件里硬编码 BCrypt 散列。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class AdminUserInitializer implements ApplicationRunner {

    private final SysUserMapper sysUserMapper;

    @Override
    public void run(org.springframework.boot.ApplicationArguments args) {
        if (sysUserMapper.selectCount(null) > 0) {
            return;
        }
        String initPassword = System.getenv().getOrDefault("TSERP_ADMIN_INIT_PASSWORD", "admin123");
        SysUser admin = new SysUser();
        admin.setUsername("admin");
        admin.setPasswordHash(BCrypt.hashpw(initPassword));
        admin.setRealName("系统管理员");
        admin.setRoleCodes(RoleCode.ADMIN.name());
        admin.setEnabled(1);
        sysUserMapper.insert(admin);
        log.warn("已初始化管理员账号 admin（首次启动），请尽快登录后修改默认密码");
    }
}
