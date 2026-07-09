package com.tserp.oms.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.order.OrderVO;
import com.tserp.api.enums.OrderStatus;
import com.tserp.channel.adapter.ChannelOrderDTO;

/**
 * 订单归集（03 文档 3.3/6.2）
 *
 * @author tserp
 */
public interface OrderService {

    /**
     * 渠道订单入库（拉单/回调统一入口）：
     * 幂等（channel+channelOrderNo 去重）→ 回查 listing → 锁定 book_item
     * （SINGLE 锁指定册；AGGR 按 inbound_at FIFO 条件锁定）→ 建单 WAIT_SHIP。
     * 锁定失败=超卖异常，订单落库标记 REFUNDING（T4.2 接入人工处理队列与跨渠道联动）。
     *
     * @return 新建订单ID；重复订单返回 null
     */
    Long ingest(String channel, ChannelOrderDTO dto);

    PageVO<OrderVO> page(long current, long size, String channel, String status);

    /** 按状态计数（工作台统计用） */
    long countByStatus(OrderStatus status);
}
