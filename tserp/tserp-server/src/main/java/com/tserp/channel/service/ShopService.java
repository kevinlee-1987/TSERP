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

    /** 保存授权信息（secret 加密存储）；OAuth 全流程随真实平台应用接入 */
    void save(Long id, String appKey, String appSecret, Boolean enabled);

    /**
     * 刷新到期 token：token_expire_at 在 days 天内（含已过期）的启用店铺
     *
     * @return 刷新成功数
     */
    int refreshExpiring(int days);

    /** 手动设置过期时间（联调/测试） */
    void setTokenExpire(Long id, LocalDateTime expireAt);
}
