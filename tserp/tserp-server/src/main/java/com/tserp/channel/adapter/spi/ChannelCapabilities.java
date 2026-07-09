package com.tserp.channel.adapter.spi;

import java.util.EnumSet;

/**
 * 渠道能力声明（06 文档 §2）。每个适配器实现此接口声明它属于哪个渠道、支持哪些能力；
 * 具体能力方法由对应的 {@link ProductAdapter}/{@link StockAdapter}/{@link OrderAdapter}/
 * {@link LogisticsAdapter}/{@link AfterSaleAdapter} 分别实现——支持哪个就 implement 哪个，
 * 不支持的不实现（而非空桩假装成功）。
 *
 * @author tserp
 */
public interface ChannelCapabilities {

    /** 渠道码，对应 Channel 枚举 name */
    String channel();

    /** 本适配器（针对该渠道）实际支持的能力集合 */
    EnumSet<Capability> capabilities();
}
