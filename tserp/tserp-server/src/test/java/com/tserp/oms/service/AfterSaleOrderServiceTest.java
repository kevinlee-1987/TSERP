package com.tserp.oms.service;

import com.tserp.channel.adapter.ChannelAfterSaleDTO;
import com.tserp.channel.adapter.spi.AfterSaleAdapter;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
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
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 售后单 canonical 服务：DTO→表映射/幂等 upsert；同意/拒绝/质检联动一书一码退货入库 + 回传平台。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AfterSaleOrderServiceTest {

    @Mock
    private AfterSaleOrderMapper mapper;
    @Mock
    private OrderMapper orderMapper;
    @Mock
    private ChannelGateway channelGateway;
    @Mock
    private ReturnInboundService returnInboundService;
    @Mock
    private AfterSaleAdapter afterSaleAdapter;
    @InjectMocks
    private AfterSaleOrderService service;

    private AfterSaleOrder aso(String type, String status, Long orderId) {
        AfterSaleOrder as = new AfterSaleOrder();
        as.setId(7L);
        as.setChannel("PDD");
        as.setChannelAsNo("AS-1001");
        as.setType(type);
        as.setStatus(status);
        as.setOrderId(orderId);
        return as;
    }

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

    @Test
    @DisplayName("agree(退货): PENDING→AGREED + 退货入库联动 + 回传平台同意")
    void agreeReturnDrivesInboundAndChannel() {
        when(mapper.selectById(7L)).thenReturn(aso("RETURN_REFUND", "PENDING", 555L));
        when(channelGateway.supports("PDD", Capability.AFTER_SALE)).thenReturn(true);
        when(channelGateway.afterSale("PDD")).thenReturn(afterSaleAdapter);

        service.agree(7L, 9L);

        verify(returnInboundService).receiveReturn(eq(555L), any());
        verify(afterSaleAdapter).agree("AS-1001");
        ArgumentCaptor<AfterSaleOrder> cap = ArgumentCaptor.forClass(AfterSaleOrder.class);
        verify(mapper).updateById(cap.capture());
        assertEquals("AGREED", cap.getValue().getStatus());
    }

    @Test
    @DisplayName("agree(仅退款): 不动库存，仍回传平台 + AGREED")
    void agreeRefundOnlyNoInbound() {
        when(mapper.selectById(7L)).thenReturn(aso("REFUND_ONLY", "PENDING", 555L));
        when(channelGateway.supports("PDD", Capability.AFTER_SALE)).thenReturn(true);
        when(channelGateway.afterSale("PDD")).thenReturn(afterSaleAdapter);

        service.agree(7L, 9L);

        verify(returnInboundService, never()).receiveReturn(any(), any());
        verify(afterSaleAdapter).agree("AS-1001");
    }

    @Test
    @DisplayName("agree: 非 PENDING 拒绝处理")
    void agreeRejectsNonPending() {
        when(mapper.selectById(7L)).thenReturn(aso("RETURN_REFUND", "AGREED", 555L));
        assertThrows(BizException.class, () -> service.agree(7L, 9L));
        verify(returnInboundService, never()).receiveReturn(any(), any());
    }

    @Test
    @DisplayName("agree(退货): 未关联本地订单 → 报错，不入库")
    void agreeReturnWithoutOrderFails() {
        when(mapper.selectById(7L)).thenReturn(aso("RETURN_REFUND", "PENDING", null));
        assertThrows(BizException.class, () -> service.agree(7L, 9L));
        verify(returnInboundService, never()).receiveReturn(any(), any());
    }

    @Test
    @DisplayName("reject: PENDING→REJECTED + 回传平台拒绝")
    void rejectDrivesChannel() {
        when(mapper.selectById(7L)).thenReturn(aso("RETURN_REFUND", "PENDING", 555L));
        when(channelGateway.supports("PDD", Capability.AFTER_SALE)).thenReturn(true);
        when(channelGateway.afterSale("PDD")).thenReturn(afterSaleAdapter);

        service.reject(7L, "商品无质量问题");

        verify(afterSaleAdapter).reject("AS-1001", "商品无质量问题");
        ArgumentCaptor<AfterSaleOrder> cap = ArgumentCaptor.forClass(AfterSaleOrder.class);
        verify(mapper).updateById(cap.capture());
        assertEquals("REJECTED", cap.getValue().getStatus());
    }

    @Test
    @DisplayName("recheck: AGREED→CLOSED + 委托退货质检")
    void recheckClosesAndDelegates() {
        when(mapper.selectById(7L)).thenReturn(aso("RETURN_REFUND", "AGREED", 555L));

        service.recheck(7L, true, "P7", 9L);

        verify(returnInboundService).recheck(eq(555L), eq(true), eq("P7"), eq(9L), any());
        ArgumentCaptor<AfterSaleOrder> cap = ArgumentCaptor.forClass(AfterSaleOrder.class);
        verify(mapper).updateById(cap.capture());
        assertEquals("CLOSED", cap.getValue().getStatus());
    }

    @Test
    @DisplayName("recheck: 非 AGREED 拒绝质检")
    void recheckRejectsNonAgreed() {
        when(mapper.selectById(7L)).thenReturn(aso("RETURN_REFUND", "PENDING", 555L));
        assertThrows(BizException.class, () -> service.recheck(7L, true, "P7", 9L));
        verify(returnInboundService, never()).recheck(any(), anyBoolean(), any(), any(), any());
    }
}
