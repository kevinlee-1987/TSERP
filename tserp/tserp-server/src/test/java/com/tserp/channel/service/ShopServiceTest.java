package com.tserp.channel.service;

import com.tserp.channel.adapter.ChannelAdapter;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.mapper.ChannelShopMapper;
import com.tserp.channel.service.impl.ShopServiceImpl;
import com.tserp.infra.alert.AlertService;
import com.tserp.infra.crypto.AesCipher;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T5.5：秘钥加密存储 + token 到期刷新 + 失败告警
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShopServiceTest {

    @Mock
    private ChannelShopMapper shopMapper;

    @Mock
    private ChannelGateway channelGateway;

    @Mock
    private AlertService alertService;

    @Mock
    private ChannelAdapter adapter;

    private final AesCipher aesCipher = new AesCipher("test-key");

    @Test
    @DisplayName("AES 加解密往返一致, 密文非明文, 脱敏保留前3后2")
    void aesRoundTrip() {
        String secret = "super-secret-app-key-123";
        String cipher = aesCipher.encrypt(secret);

        assertNotEquals(secret, cipher);
        assertEquals(secret, aesCipher.decrypt(cipher));
        assertEquals("sup****23", AesCipher.mask(secret));
    }

    private ShopServiceImpl service() {
        return new ShopServiceImpl(shopMapper, channelGateway, aesCipher, alertService);
    }

    @Test
    @DisplayName("保存授权: appSecret 加密入库, DB 不落明文")
    void saveEncryptsSecret() {
        ChannelShop shop = new ChannelShop();
        shop.setId(1L);
        when(shopMapper.selectById(1L)).thenReturn(shop);

        service().save(1L, "key123456", "plain-secret", null, null, true);

        ArgumentCaptor<ChannelShop> captor = ArgumentCaptor.forClass(ChannelShop.class);
        verify(shopMapper).updateById(captor.capture());
        String stored = captor.getValue().getAppSecretEnc();
        assertNotEquals("plain-secret", stored);
        assertEquals("plain-secret", aesCipher.decrypt(stored));
    }

    @Test
    @DisplayName("到期刷新: 3天内到期店铺 → adapter.refreshToken, 到期时间更新")
    void refreshExpiringShops() {
        ChannelShop expiring = new ChannelShop();
        expiring.setId(1L);
        expiring.setChannel("KONGFZ");
        expiring.setShopName("Mock孔夫子书店");
        expiring.setTokenExpireAt(LocalDateTime.now().plusDays(1));
        when(shopMapper.selectList(any())).thenReturn(List.of(expiring));
        when(channelGateway.adapter("KONGFZ")).thenReturn(adapter);
        LocalDateTime newExpiry = LocalDateTime.now().plusDays(30);
        when(adapter.refreshToken(1L)).thenReturn(newExpiry);

        int refreshed = service().refreshExpiring(3);

        assertEquals(1, refreshed);
        ArgumentCaptor<ChannelShop> captor = ArgumentCaptor.forClass(ChannelShop.class);
        verify(shopMapper).updateById(captor.capture());
        assertEquals(newExpiry, captor.getValue().getTokenExpireAt());
    }

    @Test
    @DisplayName("刷新失败 → 告警进消息中心, 不中断其他店铺")
    void refreshFailureAlerts() {
        ChannelShop shop = new ChannelShop();
        shop.setId(1L);
        shop.setChannel("PDD");
        shop.setShopName("Mock拼多多店");
        shop.setTokenExpireAt(LocalDateTime.now());
        when(shopMapper.selectList(any())).thenReturn(List.of(shop));
        when(channelGateway.adapter("PDD")).thenReturn(adapter);
        when(adapter.refreshToken(1L)).thenThrow(new RuntimeException("auth expired"));

        int refreshed = service().refreshExpiring(3);

        assertEquals(0, refreshed);
        verify(alertService).alert(anyString(), anyString());
    }

    @Test
    @DisplayName("列表脱敏: 不返回 secret, appKey 掩码")
    void listMasksSensitiveFields() {
        ChannelShop shop = new ChannelShop();
        shop.setId(1L);
        shop.setChannel("KONGFZ");
        shop.setShopName("店");
        shop.setAppKey("key123456");
        shop.setAppSecretEnc(aesCipher.encrypt("s"));
        when(shopMapper.selectList(any())).thenReturn(List.of(shop));

        var row = service().list().get(0);

        assertEquals("key****56", row.get("appKeyMasked"));
        assertEquals(true, row.get("hasSecret"));
        assertTrue(row.keySet().stream().noneMatch(k -> k.toLowerCase().contains("secret") && !k.equals("hasSecret")));
    }
}
