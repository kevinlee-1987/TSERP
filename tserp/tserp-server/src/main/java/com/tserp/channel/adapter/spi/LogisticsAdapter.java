package com.tserp.channel.adapter.spi;

/**
 * 物流能力（{@link Capability#LOGISTICS}）：发货回传。
 * 轨迹查询（queryTrace）留待 T6.2 canonical 物流单时补。
 *
 * @author tserp
 */
public interface LogisticsAdapter extends ChannelCapabilities {

    /** 发货回传 */
    void pushShipment(String channelOrderNo, String carrier, String trackingNo);
}
