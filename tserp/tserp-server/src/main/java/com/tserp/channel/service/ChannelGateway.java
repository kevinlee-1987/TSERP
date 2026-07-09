package com.tserp.channel.service;

import com.tserp.channel.adapter.spi.AfterSaleAdapter;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.adapter.spi.LogisticsAdapter;
import com.tserp.channel.adapter.spi.OrderAdapter;
import com.tserp.channel.adapter.spi.ProductAdapter;
import com.tserp.channel.adapter.spi.StockAdapter;
import com.tserp.channel.entity.ChannelShop;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * 渠道网关：按「渠道 × 能力」路由适配器（06 文档 §2）。
 * 平台不支持某能力时明确抛错而非假装成功；调用方可先用 {@link #supports} 优雅跳过。
 *
 * @author tserp
 */
public interface ChannelGateway {

    /** 商品能力适配器；无则抛「渠道X不支持商品能力」 */
    ProductAdapter product(String channel);

    /** 库存能力适配器（防超卖联动唯一入口） */
    StockAdapter stock(String channel);

    /** 订单能力适配器 */
    OrderAdapter order(String channel);

    /** 物流能力适配器 */
    LogisticsAdapter logistics(String channel);

    /** 售后能力适配器 */
    AfterSaleAdapter afterSale(String channel);

    /** 该渠道是否支持某能力（调用方据此跳过，不必 try/catch） */
    boolean supports(String channel, Capability capability);

    /** 刷新店铺授权 token，返回新过期时间（授权层，独立于业务能力） */
    LocalDateTime refreshToken(String channel, Long shopId);

    /** 渠道下启用的店铺（当前每渠道一间） */
    Optional<ChannelShop> enabledShop(String channel);

    List<ChannelShop> listShops();
}
