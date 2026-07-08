package com.tserp.channel.adapter.spi;

import com.tserp.channel.adapter.ChannelAfterSaleDTO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 售后能力（{@link Capability#AFTER_SALE}）：退款/退货/换货。
 * T6.1 仅定义接口；真实实现 + canonical 落库（after_sale_order）+ 退货入库联动一书一码 留 T6.3。
 *
 * @author tserp
 */
public interface AfterSaleAdapter extends ChannelCapabilities {

    /** 拉取 since 之后的售后单 */
    List<ChannelAfterSaleDTO> pullAfterSales(LocalDateTime since);

    /** 同意售后 */
    void agree(String channelAfterSaleNo);

    /** 拒绝售后 */
    void reject(String channelAfterSaleNo, String reason);
}
