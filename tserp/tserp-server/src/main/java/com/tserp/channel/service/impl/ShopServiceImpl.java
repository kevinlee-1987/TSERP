package com.tserp.channel.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.mapper.ChannelShopMapper;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.channel.service.ShopService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.alert.AlertService;
import com.tserp.infra.crypto.AesCipher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShopServiceImpl implements ShopService {

    private final ChannelShopMapper shopMapper;
    private final ChannelGateway channelGateway;
    private final AesCipher aesCipher;
    private final AlertService alertService;

    @Override
    public List<Map<String, Object>> list() {
        return shopMapper.selectList(Wrappers.<ChannelShop>lambdaQuery().orderByAsc(ChannelShop::getId))
                .stream().<Map<String, Object>>map(shop -> {
                    Map<String, Object> row = new LinkedHashMap<>();
                    row.put("id", shop.getId());
                    row.put("channel", shop.getChannel());
                    row.put("shopName", shop.getShopName());
                    row.put("appKeyMasked", AesCipher.mask(shop.getAppKey()));
                    row.put("hasSecret", CharSequenceUtil.isNotBlank(shop.getAppSecretEnc()));
                    row.put("tokenExpireAt", shop.getTokenExpireAt());
                    row.put("enabled", shop.getEnabled() != null && shop.getEnabled() == 1);
                    return row;
                }).toList();
    }

    @Override
    public void save(Long id, String appKey, String appSecret, String accessToken, String refreshToken, Boolean enabled) {
        ChannelShop shop = shopMapper.selectById(id);
        if (shop == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "店铺不存在");
        }
        if (CharSequenceUtil.isNotBlank(appKey)) {
            shop.setAppKey(appKey);
        }
        if (CharSequenceUtil.isNotBlank(appSecret)) {
            // 秘钥 AES 加密入库（硬性约束5）
            shop.setAppSecretEnc(aesCipher.encrypt(appSecret));
        }
        // 商家自用/自研应用：控制台直接拿的 access_token 粘贴录入（AES 加密）。
        // 永久令牌无需自动刷新 → 过期时间置远期，既让列表显示「已授权」，又让刷新任务跳过（不在 N 天窗口内）。
        if (CharSequenceUtil.isNotBlank(accessToken)) {
            shop.setAccessTokenEnc(aesCipher.encrypt(accessToken));
            if (shop.getTokenExpireAt() == null) {
                shop.setTokenExpireAt(LocalDateTime.now().plusYears(100));
            }
        }
        if (CharSequenceUtil.isNotBlank(refreshToken)) {
            shop.setRefreshTokenEnc(aesCipher.encrypt(refreshToken));
        }
        if (enabled != null) {
            shop.setEnabled(enabled ? 1 : 0);
        }
        shopMapper.updateById(shop);
    }

    @Override
    public int refreshExpiring(int days) {
        List<ChannelShop> expiring = shopMapper.selectList(Wrappers.<ChannelShop>lambdaQuery()
                .eq(ChannelShop::getEnabled, 1)
                .isNotNull(ChannelShop::getTokenExpireAt)
                .le(ChannelShop::getTokenExpireAt, LocalDateTime.now().plusDays(days)));
        int refreshed = 0;
        for (ChannelShop shop : expiring) {
            try {
                LocalDateTime newExpiry = channelGateway.adapter(shop.getChannel()).refreshToken(shop.getId());
                shop.setTokenExpireAt(newExpiry);
                shopMapper.updateById(shop);
                refreshed++;
                log.info("店铺 {}({}) token 已刷新至 {}", shop.getShopName(), shop.getChannel(), newExpiry);
            } catch (Exception e) {
                alertService.alert("店铺 token 刷新失败",
                        String.format("%s(%s) 到期时间 %s: %s", shop.getShopName(),
                                shop.getChannel(), shop.getTokenExpireAt(), e.getMessage()));
            }
        }
        return refreshed;
    }

    @Override
    public void setTokenExpire(Long id, LocalDateTime expireAt) {
        ChannelShop shop = shopMapper.selectById(id);
        if (shop == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "店铺不存在");
        }
        shop.setTokenExpireAt(expireAt);
        shopMapper.updateById(shop);
    }
}
