package com.tserp.channel.adapter.spi;

import com.tserp.channel.adapter.PublishCommand;
import com.tserp.channel.adapter.PublishResult;

import java.math.BigDecimal;

/**
 * 商品能力（{@link Capability#PRODUCT}）：上架 / 改价 / 下架。
 *
 * @author tserp
 */
public interface ProductAdapter extends ChannelCapabilities {

    /** 上架，返回平台商品ID（RPA 半自动通道返回 PENDING_MANUAL 占位） */
    PublishResult publish(PublishCommand command);

    /** 改价 */
    void updatePrice(String channelItemId, BigDecimal price);

    /** 下架 */
    void offShelf(String channelItemId);
}
