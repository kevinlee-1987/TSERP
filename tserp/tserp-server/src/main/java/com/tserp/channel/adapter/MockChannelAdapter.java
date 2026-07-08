package com.tserp.channel.adapter;

import cn.hutool.core.util.IdUtil;
import com.tserp.channel.adapter.spi.AfterSaleAdapter;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.adapter.spi.ChannelAuthAdapter;
import com.tserp.channel.adapter.spi.LogisticsAdapter;
import com.tserp.channel.adapter.spi.OrderAdapter;
import com.tserp.channel.adapter.spi.ProductAdapter;
import com.tserp.channel.adapter.spi.StockAdapter;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.EnumSet;
import java.util.List;

/**
 * Mock 渠道适配器：全链路打通用，所有动作留痕（05 文档执行提示3：真实 key 前一律 Mock）。
 * 声明并实现全部能力（PRODUCT/STOCK/ORDER/LOGISTICS/AFTER_SALE + 授权刷新），
 * 作为各渠道真实适配器就绪前的兜底。
 *
 * @author tserp
 */
@Slf4j
@RequiredArgsConstructor
public class MockChannelAdapter implements ProductAdapter, StockAdapter, OrderAdapter,
        LogisticsAdapter, AfterSaleAdapter, ChannelAuthAdapter {

    private static final EnumSet<Capability> ALL = EnumSet.allOf(Capability.class);

    private final String channel;
    private final MockCallRecorder recorder;
    private final MockOrderStore orderStore;

    @Override
    public String channel() {
        return channel;
    }

    @Override
    public EnumSet<Capability> capabilities() {
        return ALL;
    }

    // ---- PRODUCT ----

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
    public void offShelf(String channelItemId) {
        recorder.record(channel, "offShelf", channelItemId, null);
        log.info("[Mock:{}] offShelf {}", channel, channelItemId);
    }

    // ---- STOCK ----

    @Override
    public void updateStock(String channelItemId, int qty) {
        recorder.record(channel, "updateStock", channelItemId, String.valueOf(qty));
        log.info("[Mock:{}] updateStock {} → {}", channel, channelItemId, qty);
    }

    // ---- ORDER ----

    @Override
    public List<ChannelOrderDTO> pullOrders(LocalDateTime since) {
        List<ChannelOrderDTO> orders = orderStore.drain(channel);
        if (!orders.isEmpty()) {
            recorder.record(channel, "pullOrders", null, orders.size() + "单");
            log.info("[Mock:{}] pullOrders → {} 单", channel, orders.size());
        }
        return orders;
    }

    // ---- LOGISTICS ----

    @Override
    public void pushShipment(String channelOrderNo, String carrier, String trackingNo) {
        recorder.record(channel, "pushShipment", channelOrderNo, carrier + ":" + trackingNo);
        log.info("[Mock:{}] pushShipment {} {}:{}", channel, channelOrderNo, carrier, trackingNo);
    }

    // ---- AFTER_SALE（桩：Mock 无售后来源，返空/留痕） ----

    @Override
    public List<ChannelAfterSaleDTO> pullAfterSales(LocalDateTime since) {
        return List.of();
    }

    @Override
    public void agree(String channelAfterSaleNo) {
        recorder.record(channel, "afterSaleAgree", channelAfterSaleNo, null);
        log.info("[Mock:{}] afterSale agree {}", channel, channelAfterSaleNo);
    }

    @Override
    public void reject(String channelAfterSaleNo, String reason) {
        recorder.record(channel, "afterSaleReject", channelAfterSaleNo, reason);
        log.info("[Mock:{}] afterSale reject {} ({})", channel, channelAfterSaleNo, reason);
    }

    // ---- 授权刷新 ----

    @Override
    public LocalDateTime refreshToken(Long shopId) {
        LocalDateTime newExpiry = LocalDateTime.now().plusDays(30);
        recorder.record(channel, "refreshToken", String.valueOf(shopId), "→" + newExpiry.toLocalDate());
        log.info("[Mock:{}] refreshToken shop={} → {}", channel, shopId, newExpiry);
        return newExpiry;
    }
}
