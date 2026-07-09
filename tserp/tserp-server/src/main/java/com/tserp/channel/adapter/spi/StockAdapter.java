package com.tserp.channel.adapter.spi;

/**
 * 库存能力（{@link Capability#STOCK}）：聚合链接同步可售数。
 * 这是跨渠道防超卖联动的唯一出口（售罄下架、入库补货均经此）。
 *
 * @author tserp
 */
public interface StockAdapter extends ChannelCapabilities {

    /** 聚合链接同步可售数 */
    void updateStock(String channelItemId, int qty);
}
