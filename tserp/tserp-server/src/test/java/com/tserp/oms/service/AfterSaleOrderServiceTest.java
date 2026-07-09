package com.tserp.oms.service;

import com.tserp.channel.adapter.ChannelAfterSaleDTO;
import com.tserp.oms.entity.AfterSaleOrder;
import com.tserp.oms.entity.Order;
import com.tserp.oms.mapper.AfterSaleOrderMapper;
import com.tserp.oms.mapper.OrderMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 售后单 canonical 服务：DTO→表映射、按平台订单号回查 order_id、重放走 upsert（幂等由 DB uk 保证）。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
class AfterSaleOrderServiceTest {

    @Mock
    private AfterSaleOrderMapper mapper;
    @Mock
    private OrderMapper orderMapper;
    @InjectMocks
    private AfterSaleOrderService service;

    private ChannelAfterSaleDTO dto() {
        return ChannelAfterSaleDTO.builder()
                .channelAfterSaleNo("AS-1001")
                .channelOrderNo("PO-2001")
                .type("RETURN_REFUND")
                .status("PENDING")
                .reason("七天无理由")
                .refundAmount(new BigDecimal("29.90"))
                .build();
    }

    @Test
    @DisplayName("ingest: 字段映射正确 + 按平台订单号回查本地 order_id")
    void ingestMapsAndResolvesOrderId() {
        Order order = new Order();
        order.setId(555L);
        when(orderMapper.selectOne(any())).thenReturn(order);

        service.ingest("PDD", dto());

        ArgumentCaptor<AfterSaleOrder> cap = ArgumentCaptor.forClass(AfterSaleOrder.class);
        verify(mapper).upsert(cap.capture());
        AfterSaleOrder saved = cap.getValue();
        assertEquals("PDD", saved.getChannel());
        assertEquals("AS-1001", saved.getChannelAsNo());
        assertEquals(555L, saved.getOrderId());
        assertEquals("RETURN_REFUND", saved.getType());
        assertEquals("PENDING", saved.getStatus());
        assertEquals(new BigDecimal("29.90"), saved.getRefundAmount());
    }

    @Test
    @DisplayName("ingest: 找不到本地订单时 order_id 为 null，仍落库")
    void ingestWithUnknownOrder() {
        when(orderMapper.selectOne(any())).thenReturn(null);

        service.ingest("PDD", dto());

        ArgumentCaptor<AfterSaleOrder> cap = ArgumentCaptor.forClass(AfterSaleOrder.class);
        verify(mapper).upsert(cap.capture());
        assertNull(cap.getValue().getOrderId());
    }

    @Test
    @DisplayName("重放同一售后单两次都走 upsert（幂等交 DB uk_ch_as）")
    void replayGoesThroughUpsert() {
        when(orderMapper.selectOne(any())).thenReturn(null);
        service.ingest("PDD", dto());
        service.ingest("PDD", dto());
        verify(mapper, times(2)).upsert(any(AfterSaleOrder.class));
    }
}
