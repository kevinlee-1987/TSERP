package com.tserp.channel.adapter.spi;

/**
 * 平台能力枚举（06 文档 §2）。中台按「渠道×能力」路由：
 * 平台声明支持哪些能力，不支持的由 ChannelGateway 明确抛错而非假装成功。
 *
 * @author tserp
 */
public enum Capability {
    /** 商品：上架/改价/下架 */
    PRODUCT,
    /** 库存：聚合链接同步可售数（防超卖联动唯一入口） */
    STOCK,
    /** 订单：拉取已付款订单 */
    ORDER,
    /** 物流：发货回传/轨迹 */
    LOGISTICS,
    /** 售后：退款/退货/换货（接口先定，实现留 T6.3） */
    AFTER_SALE
}
