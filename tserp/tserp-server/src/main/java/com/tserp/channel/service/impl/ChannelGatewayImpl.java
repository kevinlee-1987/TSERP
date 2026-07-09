package com.tserp.channel.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.Channel;
import com.tserp.channel.adapter.Alibaba1688Adapter;
import com.tserp.channel.adapter.MockCallRecorder;
import com.tserp.channel.adapter.MockChannelAdapter;
import com.tserp.channel.adapter.MockOrderStore;
import com.tserp.channel.adapter.spi.AfterSaleAdapter;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.adapter.spi.ChannelAuthAdapter;
import com.tserp.channel.adapter.spi.ChannelCapabilities;
import com.tserp.channel.adapter.spi.LogisticsAdapter;
import com.tserp.channel.adapter.spi.OrderAdapter;
import com.tserp.channel.adapter.spi.ProductAdapter;
import com.tserp.channel.adapter.spi.StockAdapter;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.mapper.ChannelShopMapper;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * 渠道网关：按「渠道 × 能力」注册与路由（06 文档 §2）。
 * 全渠道先用 {@link MockChannelAdapter} 铺底（声明全能力），真实适配器（如 {@link Alibaba1688Adapter}）
 * 就绪后按其声明的能力覆盖对应条目——未覆盖的能力仍走 Mock，未声明的能力查询直接抛错。
 *
 * @author tserp
 */
@Service
public class ChannelGatewayImpl implements ChannelGateway {

    private final ChannelShopMapper shopMapper;
    /** channel → (capability → 实现该能力的适配器) */
    private final Map<String, Map<Capability, ChannelCapabilities>> registry = new HashMap<>();
    /** channel → 授权刷新适配器 */
    private final Map<String, ChannelAuthAdapter> authAdapters = new HashMap<>();

    public ChannelGatewayImpl(ChannelShopMapper shopMapper, MockCallRecorder recorder,
                              MockOrderStore orderStore, Alibaba1688Adapter ali1688Adapter) {
        this.shopMapper = shopMapper;
        // 全渠道 Mock 铺底（声明全能力）
        for (Channel c : Channel.values()) {
            register(new MockChannelAdapter(c.name(), recorder, orderStore));
        }
        // 真实适配器覆盖其声明的能力（后注册覆盖先注册）
        register(ali1688Adapter);
    }

    /** 按适配器声明的能力登记到注册表；同时收集授权刷新适配器 */
    private void register(ChannelCapabilities adapter) {
        Map<Capability, ChannelCapabilities> caps =
                registry.computeIfAbsent(adapter.channel(), k -> new EnumMap<>(Capability.class));
        for (Capability cap : adapter.capabilities()) {
            caps.put(cap, adapter);
        }
        if (adapter instanceof ChannelAuthAdapter auth) {
            authAdapters.put(adapter.channel(), auth);
        }
    }

    @Override
    public ProductAdapter product(String channel) {
        return require(channel, Capability.PRODUCT, ProductAdapter.class);
    }

    @Override
    public StockAdapter stock(String channel) {
        return require(channel, Capability.STOCK, StockAdapter.class);
    }

    @Override
    public OrderAdapter order(String channel) {
        return require(channel, Capability.ORDER, OrderAdapter.class);
    }

    @Override
    public LogisticsAdapter logistics(String channel) {
        return require(channel, Capability.LOGISTICS, LogisticsAdapter.class);
    }

    @Override
    public AfterSaleAdapter afterSale(String channel) {
        return require(channel, Capability.AFTER_SALE, AfterSaleAdapter.class);
    }

    @Override
    public boolean supports(String channel, Capability capability) {
        Map<Capability, ChannelCapabilities> caps = registry.get(channel);
        return caps != null && caps.containsKey(capability);
    }

    @Override
    public LocalDateTime refreshToken(String channel, Long shopId) {
        ChannelAuthAdapter auth = authAdapters.get(channel);
        if (auth == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "渠道 " + channel + " 不支持授权刷新");
        }
        return auth.refreshToken(shopId);
    }

    private <T> T require(String channel, Capability cap, Class<T> type) {
        Map<Capability, ChannelCapabilities> caps = registry.get(channel);
        if (caps == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "未知渠道: " + channel);
        }
        ChannelCapabilities adapter = caps.get(cap);
        if (adapter == null) {
            throw new BizException(ErrorCode.PARAM_ERROR,
                    "渠道 " + channel + " 不支持" + capLabel(cap) + "能力");
        }
        return type.cast(adapter);
    }

    private static String capLabel(Capability cap) {
        return switch (cap) {
            case PRODUCT -> "商品";
            case STOCK -> "库存";
            case ORDER -> "订单";
            case LOGISTICS -> "物流";
            case AFTER_SALE -> "售后";
        };
    }

    @Override
    public Optional<ChannelShop> enabledShop(String channel) {
        return Optional.ofNullable(shopMapper.selectOne(Wrappers.<ChannelShop>lambdaQuery()
                .eq(ChannelShop::getChannel, channel)
                .eq(ChannelShop::getEnabled, 1)
                .last("LIMIT 1")));
    }

    @Override
    public List<ChannelShop> listShops() {
        return shopMapper.selectList(null);
    }
}
