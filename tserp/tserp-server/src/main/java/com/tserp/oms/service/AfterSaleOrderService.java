package com.tserp.oms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.channel.adapter.ChannelAfterSaleDTO;
import com.tserp.oms.entity.AfterSaleOrder;
import com.tserp.oms.entity.Order;
import com.tserp.oms.mapper.AfterSaleOrderMapper;
import com.tserp.oms.mapper.OrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 售后单（canonical）服务：AfterSaleAdapter 拉单/回调映射入库，(channel, channel_as_no) 幂等 upsert。
 * 退货入库联动一书一码（回 book_item + stock_log + 防超卖补货）留 T6.3 真实适配器实现。
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AfterSaleOrderService {

    private final AfterSaleOrderMapper mapper;
    private final OrderMapper orderMapper;

    /** 从渠道售后 DTO 落 canonical 表；按平台订单号回查本地 order_id；幂等（重放覆盖状态）。 */
    public void ingest(String channel, ChannelAfterSaleDTO dto) {
        AfterSaleOrder o = new AfterSaleOrder();
        o.setChannel(channel);
        o.setChannelAsNo(dto.getChannelAfterSaleNo());
        o.setOrderId(resolveOrderId(channel, dto.getChannelOrderNo()));
        o.setType(dto.getType());
        o.setStatus(dto.getStatus());
        o.setReason(dto.getReason());
        o.setRefundAmount(dto.getRefundAmount());
        mapper.upsert(o);
        log.info("售后单入库 {}/{} type={} status={}", channel, dto.getChannelAfterSaleNo(),
                dto.getType(), dto.getStatus());
    }

    public PageVO<AfterSaleOrder> page(long current, long size, String channel, String status) {
        IPage<AfterSaleOrder> p = mapper.selectPage(new Page<>(current, size),
                Wrappers.<AfterSaleOrder>lambdaQuery()
                        .eq(channel != null && !channel.isBlank(), AfterSaleOrder::getChannel, channel)
                        .eq(status != null && !status.isBlank(), AfterSaleOrder::getStatus, status)
                        .orderByDesc(AfterSaleOrder::getId));
        return new PageVO<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize());
    }

    private Long resolveOrderId(String channel, String channelOrderNo) {
        if (channelOrderNo == null || channelOrderNo.isBlank()) {
            return null;
        }
        Order order = orderMapper.selectOne(Wrappers.<Order>lambdaQuery()
                .eq(Order::getChannel, channel)
                .eq(Order::getChannelOrderNo, channelOrderNo)
                .last("LIMIT 1"));
        return order == null ? null : order.getId();
    }
}
