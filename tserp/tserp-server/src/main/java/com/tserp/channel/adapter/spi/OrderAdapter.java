package com.tserp.channel.adapter.spi;

import com.tserp.channel.adapter.ChannelOrderDTO;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单能力（{@link Capability#ORDER}）：拉取指定时间后的已付款订单（轮询 Job 调用）。
 * 回调推送为主、拉取兜底（06 文档 §2）。
 *
 * @author tserp
 */
public interface OrderAdapter extends ChannelCapabilities {

    /** 拉取 since 之后的已付款订单 */
    List<ChannelOrderDTO> pullOrders(LocalDateTime since);
}
