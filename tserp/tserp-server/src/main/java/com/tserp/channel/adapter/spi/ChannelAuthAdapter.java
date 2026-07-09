package com.tserp.channel.adapter.spi;

import java.time.LocalDateTime;

/**
 * 授权刷新能力（06 文档 §3 授权层，独立于 5 个业务能力）：到期前自动刷新 token。
 * OAuth 型平台实现真实刷新；自研/永久 token 或 Mock 返回顺延的过期时间。
 *
 * @author tserp
 */
public interface ChannelAuthAdapter extends ChannelCapabilities {

    /**
     * 刷新指定店铺的授权 token。
     *
     * @return 新的过期时间
     */
    LocalDateTime refreshToken(Long shopId);
}
