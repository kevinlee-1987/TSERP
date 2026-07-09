package com.tserp.channel.service;

import com.tserp.channel.adapter.Alibaba1688Adapter;
import com.tserp.channel.adapter.MockCallRecorder;
import com.tserp.channel.adapter.MockChannelAdapter;
import com.tserp.channel.adapter.MockOrderStore;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.mapper.ChannelShopMapper;
import com.tserp.channel.service.impl.ChannelGatewayImpl;
import com.tserp.common.exception.BizException;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.EnumSet;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 渠道网关能力路由（T6.1）：全渠道 Mock 铺底，真实适配器按声明的能力覆盖；
 * 未声明的能力（如 1688 无售后）不注册 → supports=false / 未知渠道抛错。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ChannelGatewayTest {

    @Mock
    private ChannelShopMapper shopMapper;
    @Mock
    private MockCallRecorder recorder;
    @Mock
    private MockOrderStore orderStore;
    @Mock
    private Alibaba1688Adapter ali;

    private ChannelGateway gateway() {
        when(ali.channel()).thenReturn("ALIBABA_1688");
        when(ali.capabilities()).thenReturn(
                EnumSet.of(Capability.PRODUCT, Capability.STOCK, Capability.ORDER, Capability.LOGISTICS));
        return new ChannelGatewayImpl(shopMapper, recorder, orderStore, ali);
    }

    @Test
    @DisplayName("真实适配器覆盖其声明的能力: 1688 的 PRODUCT/ORDER 路由到真实适配器而非 Mock")
    void realAdapterOverridesDeclaredCapabilities() {
        ChannelGateway gateway = gateway();
        assertSame(ali, gateway.product("ALIBABA_1688"));
        assertSame(ali, gateway.order("ALIBABA_1688"));
    }

    @Test
    @DisplayName("枚举内渠道未被真实适配器覆盖的能力回落 Mock: 1688 无独立售后适配 → AFTER_SALE 由 Mock 兜底(Mock-first)")
    void undeclaredCapabilityFallsBackToMock() {
        ChannelGateway gateway = gateway();
        // 1688 声明了 PRODUCT(真实 ali 覆盖)；未声明 AFTER_SALE，但 1688 在 Channel 枚举内故由 Mock 兜底
        assertTrue(gateway.supports("ALIBABA_1688", Capability.PRODUCT));
        assertTrue(gateway.supports("ALIBABA_1688", Capability.AFTER_SALE));
        // PRODUCT 走真实 ali（覆盖），AFTER_SALE 走 Mock（兜底）
        assertSame(ali, gateway.product("ALIBABA_1688"));
    }

    @Test
    @DisplayName("Channel 枚举渠道由 Mock 铺底: PDD 全能力可用且为 Mock 适配器")
    void mockBacksEnumChannels() {
        ChannelGateway gateway = gateway();
        assertTrue(gateway.supports("PDD", Capability.ORDER));
        assertTrue(gateway.supports("PDD", Capability.AFTER_SALE));
        assertInstanceOf(MockChannelAdapter.class, gateway.product("PDD"));
    }

    @Test
    @DisplayName("未知渠道 → 抛错")
    void unknownChannelThrows() {
        ChannelGateway gateway = gateway();
        assertThrows(BizException.class, () -> gateway.product("NOPE"));
        assertFalse(gateway.supports("NOPE", Capability.PRODUCT));
    }

    @Test
    @DisplayName("授权刷新委派给声明了授权能力的适配器")
    void refreshTokenDelegatesToAuthAdapter() {
        LocalDateTime newExpiry = LocalDateTime.now().plusDays(30);
        when(ali.refreshToken(1L)).thenReturn(newExpiry);
        ChannelGateway gateway = gateway();

        assertSame(newExpiry, gateway.refreshToken("ALIBABA_1688", 1L));
        verify(ali).refreshToken(1L);
    }
}
