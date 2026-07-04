package com.tserp.channel.service;

import com.tserp.channel.adapter.ChannelAdapter;
import com.tserp.channel.entity.ChannelShop;

import java.util.List;
import java.util.Optional;

/**
 * 渠道网关：按渠道码路由适配器 + 店铺查询
 *
 * @author tserp
 */
public interface ChannelGateway {

    ChannelAdapter adapter(String channel);

    /** 渠道下启用的店铺（当前每渠道一间） */
    Optional<ChannelShop> enabledShop(String channel);

    List<ChannelShop> listShops();
}
