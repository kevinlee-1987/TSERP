package com.tserp.channel.service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 店铺授权管理（秘钥 AES 加密入库，展示脱敏）
 *
 * @author tserp
 */
public interface ShopService {

    /** 店铺列表（appKey 脱敏，不返回 secret/token 明文） */
    List<Map<String, Object>> list();

    /**
     * 保存授权信息（secret/token 均 AES 加密存储）。
     * accessToken/refreshToken 供**商家自用/自研应用**：从开放平台控制台直接拿到令牌粘贴录入，
     * 不走浏览器 OAuth 回调。为空则不改动原值。
     */
    void save(Long id, String appKey, String appSecret, String accessToken, String refreshToken, Boolean enabled);

    /**
     * 刷新到期 token：token_expire_at 在 days 天内（含已过期）的启用店铺
     *
     * @return 刷新成功数
     */
    int refreshExpiring(int days);

    /** 手动设置过期时间（联调/测试） */
    void setTokenExpire(Long id, LocalDateTime expireAt);
}
