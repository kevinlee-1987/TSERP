package com.tserp.channel.adapter;

import org.springframework.stereotype.Component;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Mock 渠道订单池：测试/联调时向渠道"注入"订单，拉单 Job 消费（模拟平台出单）
 *
 * @author tserp
 */
@Component
public class MockOrderStore {

    private final Map<String, List<ChannelOrderDTO>> pending = new ConcurrentHashMap<>();

    public void inject(String channel, ChannelOrderDTO order) {
        pending.computeIfAbsent(channel, k -> new ArrayList<>()).add(order);
    }

    /** 取走并清空该渠道的待拉订单 */
    public synchronized List<ChannelOrderDTO> drain(String channel) {
        List<ChannelOrderDTO> orders = pending.remove(channel);
        return orders == null ? List.of() : orders;
    }
}
