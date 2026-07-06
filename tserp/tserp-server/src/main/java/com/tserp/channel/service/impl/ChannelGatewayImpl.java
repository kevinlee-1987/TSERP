package com.tserp.channel.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.Channel;
import com.tserp.channel.adapter.Alibaba1688Adapter;
import com.tserp.channel.adapter.ChannelAdapter;
import com.tserp.channel.adapter.MockCallRecorder;
import com.tserp.channel.adapter.MockChannelAdapter;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.mapper.ChannelShopMapper;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * 当前全渠道 Mock；真实适配器(T3.5/T5.x)就绪后按渠道替换注册表条目
 *
 * @author tserp
 */
@Service
public class ChannelGatewayImpl implements ChannelGateway {

    private final ChannelShopMapper shopMapper;
    private final Map<String, ChannelAdapter> adapters;

    public ChannelGatewayImpl(ChannelShopMapper shopMapper, MockCallRecorder recorder,
                              com.tserp.channel.adapter.MockOrderStore orderStore,
                              Alibaba1688Adapter ali1688Adapter) {
        this.shopMapper = shopMapper;
        this.adapters = new java.util.HashMap<>(Stream.of(Channel.values())
                .collect(Collectors.toMap(Channel::name,
                        c -> (ChannelAdapter) new MockChannelAdapter(c.name(), recorder, orderStore))));
        // 真实适配器就绪的渠道，覆盖对应 Mock 条目（其余渠道仍走 Mock，直到各自 T5.x 接入）
        this.adapters.put(ali1688Adapter.channel(), ali1688Adapter);
    }

    @Override
    public ChannelAdapter adapter(String channel) {
        ChannelAdapter adapter = adapters.get(channel);
        if (adapter == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "未知渠道: " + channel);
        }
        return adapter;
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
