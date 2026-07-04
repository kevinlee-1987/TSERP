package com.tserp.system.service;

import com.tserp.api.dto.auth.LoginRequest;
import com.tserp.api.dto.auth.LoginVO;

/**
 * 登录认证服务
 *
 * @author tserp
 */
public interface AuthService {

    /**
     * 登录并签发 token
     *
     * @param req    用户名/密码
     * @param device 登录端标识：admin / pda（会话隔离）
     */
    LoginVO login(LoginRequest req, String device);

    /** 当前登录用户信息 */
    LoginVO currentUser();

    void logout();
}
