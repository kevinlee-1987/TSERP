package com.tserp.channel.adapter;

import cn.hutool.core.util.IdUtil;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;

/**
 * Mock 渠道适配器：全链路打通用，所有动作留痕（05 文档执行提示3：真实 key 前一律 Mock）
 *
 * @author tserp
 */
@Slf4j
@RequiredArgsConstructor
public class MockChannelAdapter implements ChannelAdapter {

    private final String channel;
    private final MockCallRecorder recorder;
    private final MockOrderStore orderStore;

    @Override
    public String channel() {
        return channel;
    }

    @Override
    public PublishResult publish(PublishCommand command) {
        String channelItemId = "MOCK-" + channel + "-" + IdUtil.fastSimpleUUID().substring(0, 8);
        recorder.record(channel, "publish", channelItemId,
                String.format("%s qty=%d price=%s", command.getIsbn13(), command.getQty(), command.getPrice()));
        log.info("[Mock:{}] publish {} qty={} → {}", channel, command.getIsbn13(), command.getQty(), channelItemId);
        return PublishResult.builder().success(true).channelItemId(channelItemId).build();
    }

    @Override
    public void updatePrice(String channelItemId, BigDecimal price) {
        recorder.record(channel, "updatePrice", channelItemId, price.toPlainString());
        log.info("[Mock:{}] updatePrice {} → {}", channel, channelItemId, price);
    }

    @Override
    public void updateStock(String channelItemId, int qty) {
        recorder.record(channel, "updateStock", channelItemId, String.valueOf(qty));
        log.info("[Mock:{}] updateStock {} → {}", channel, channelItemId, qty);
    }

    @Override
    public void offShelf(String channelItemId) {
        recorder.record(channel, "offShelf", channelItemId, null);
        log.info("[Mock:{}] offShelf {}", channel, channelItemId);
    }

    @Override
    public java.util.List<ChannelOrderDTO> pullOrders(java.time.LocalDateTime since) {
        java.util.List<ChannelOrderDTO> orders = orderStore.drain(channel);
        if (!orders.isEmpty()) {
            recorder.record(channel, "pullOrders", null, orders.size() + "单");
            log.info("[Mock:{}] pullOrders → {} 单", channel, orders.size());
        }
        return orders;
    }

    @Override
    public void pushShipment(String channelOrderNo, String carrier, String trackingNo) {
        recorder.record(channel, "pushShipment", channelOrderNo, carrier + ":" + trackingNo);
        log.info("[Mock:{}] pushShipment {} {}:{}", channel, channelOrderNo, carrier, trackingNo);
    }

    @Override
    public java.time.LocalDateTime refreshToken(Long shopId) {
        java.time.LocalDateTime newExpiry = java.time.LocalDateTime.now().plusDays(30);
        recorder.record(channel, "refreshToken", String.valueOf(shopId), "→" + newExpiry.toLocalDate());
        log.info("[Mock:{}] refreshToken shop={} → {}", channel, shopId, newExpiry);
        return newExpiry;
    }
}
