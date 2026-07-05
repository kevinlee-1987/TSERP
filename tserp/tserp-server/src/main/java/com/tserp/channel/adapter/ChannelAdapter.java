package com.tserp.channel.adapter;

import java.math.BigDecimal;

/**
 * 渠道适配器统一接口（03 文档 6.4）。
 * 实现优先级: MockChannelAdapter(T3.1) → KongfzRpaAdapter(T3.5)
 *           → Pdd/Taobao/Douyin(T5.1/5.2) → DZY/ZZ RPA(T5.3)
 *
 * @author tserp
 */
public interface ChannelAdapter {

    /** 渠道码，对应 Channel 枚举 name */
    String channel();

    /** 上架，返回平台商品ID（RPA 半自动通道返回 PENDING_MANUAL 占位） */
    PublishResult publish(PublishCommand command);

    void updatePrice(String channelItemId, BigDecimal price);

    /** 聚合链接同步可售数（防超卖联动核心动作） */
    void updateStock(String channelItemId, int qty);

    void offShelf(String channelItemId);

    /** 拉取指定时间后的已付款订单（轮询 Job 调用） */
    java.util.List<ChannelOrderDTO> pullOrders(java.time.LocalDateTime since);

    /** 发货回传（T4.4 接入） */
    void pushShipment(String channelOrderNo, String carrier, String trackingNo);

    /**
     * 刷新店铺授权 token（03 文档 6.4：到期前3天自动刷新）
     *
     * @return 新的过期时间
     */
    java.time.LocalDateTime refreshToken(Long shopId);
}
