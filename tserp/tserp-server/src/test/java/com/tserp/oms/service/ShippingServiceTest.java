package com.tserp.oms.service;

import com.tserp.api.dto.order.AfterSaleDTO;
import com.tserp.api.dto.order.ShipRequest;
import com.tserp.api.enums.OrderStatus;
import com.tserp.api.enums.StockAction;
import com.tserp.channel.adapter.spi.LogisticsAdapter;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.oms.entity.AfterSale;
import com.tserp.oms.entity.Order;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.entity.Shipment;
import com.tserp.oms.mapper.AfterSaleMapper;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.oms.mapper.OrderMapper;
import com.tserp.oms.mapper.ShipmentMapper;
import com.tserp.oms.service.impl.ShippingServiceImpl;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockLogService;
import org.junit.jupiter.api.BeforeEach;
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
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T4.4 AC：发货后 item=SOLD+OUTBOUND+回传；退货质检 RESALE 回 INBOUND / SCRAP 报废
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShippingServiceTest {

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private OrderItemMapper orderItemMapper;

    @Mock
    private ShipmentMapper shipmentMapper;

    @Mock
    private AfterSaleMapper afterSaleMapper;

    @Mock
    private BookItemService bookItemService;

    @Mock
    private StockLogService stockLogService;

    @Mock
    private ChannelGateway channelGateway;

    @Mock
    private com.tserp.system.service.OperationLogService operationLogService;

    @Mock
    private LogisticsAdapter adapter;

    @Mock
    private com.tserp.oms.service.LogisticsOrderService logisticsOrderService;

    @InjectMocks
    private ShippingServiceImpl shippingService;

    private Order order;

    @BeforeEach
    void setUp() {
        order = new Order();
        order.setId(1L);
        order.setChannel("KONGFZ");
        order.setChannelOrderNo("O-1");
        order.setStatus(OrderStatus.WAIT_SHIP.name());
        when(orderMapper.selectById(1L)).thenReturn(order);
        when(channelGateway.logistics("KONGFZ")).thenReturn(adapter);

        OrderItem item = new OrderItem();
        item.setOrderId(1L);
        item.setBookItemId(11L);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(item));

        BookItem book = new BookItem();
        book.setId(11L);
        book.setItemCode("TS-11");
        book.setLocationId(3L);
        book.setStatus("LOCKED");
        when(bookItemService.findById(11L)).thenReturn(Optional.of(book));
    }

    private ShipRequest shipReq() {
        ShipRequest req = new ShipRequest();
        req.setCarrier("中通");
        req.setTrackingNo("ZT123");
        req.setWeight(new BigDecimal("0.850"));
        req.setShipCost(new BigDecimal("4.50"));
        req.setPackCost(new BigDecimal("0.50"));
        return req;
    }

    @Test
    @DisplayName("AC: 发货 → item SOLD + OUTBOUND流水 + shipment成本 + 订单SHIPPED + 渠道回传")
    void shipHappyPath() {
        when(bookItemService.markSold(11L)).thenReturn(true);

        shippingService.ship(1L, shipReq(), 9L);

        verify(bookItemService).markSold(11L);
        verify(stockLogService).record(eq("TS-11"), eq(StockAction.OUTBOUND),
                eq(3L), any(), eq(9L), eq("SHIP:O-1"));
        ArgumentCaptor<Shipment> shipCaptor = ArgumentCaptor.forClass(Shipment.class);
        verify(shipmentMapper).insert(shipCaptor.capture());
        assertEquals(new BigDecimal("4.50"), shipCaptor.getValue().getShipCost());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).updateById(orderCaptor.capture());
        assertEquals(OrderStatus.SHIPPED.name(), orderCaptor.getValue().getStatus());
        verify(adapter).pushShipment("O-1", "中通", "ZT123");
    }

    @Test
    @DisplayName("非待发货订单 / 册状态异常 → 拒绝发货")
    void shipValidations() {
        order.setStatus(OrderStatus.SHIPPED.name());
        assertThrows(BizException.class, () -> shippingService.ship(1L, shipReq(), 9L));

        order.setStatus(OrderStatus.WAIT_SHIP.name());
        when(bookItemService.markSold(11L)).thenReturn(false);
        assertThrows(BizException.class, () -> shippingService.ship(1L, shipReq(), 9L));
        verify(shipmentMapper, never()).insert(any(Shipment.class));
    }

    @Test
    @DisplayName("RETURN 售后创建 → 册转退货质检 + RETURN流水 + 订单REFUNDING")
    void createReturnAfterSale() {
        when(bookItemService.receiveReturn(11L)).thenReturn(true);
        AfterSaleDTO.CreateRequest req = new AfterSaleDTO.CreateRequest();
        req.setOrderId(1L);
        req.setType("RETURN");
        req.setReason("买家不想要了");

        shippingService.createAfterSale(req);

        verify(bookItemService).receiveReturn(11L);
        verify(stockLogService).record(eq("TS-11"), eq(StockAction.RETURN), any(), any(), any(), any());
        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).updateById(captor.capture());
        assertEquals(OrderStatus.REFUNDING.name(), captor.getValue().getStatus());
    }

    private AfterSale pendingReturn() {
        AfterSale afterSale = new AfterSale();
        afterSale.setId(5L);
        afterSale.setOrderId(1L);
        afterSale.setType("RETURN");
        afterSale.setStatus("PENDING");
        return afterSale;
    }

    @Test
    @DisplayName("AC: 质检 RESALE → 册回 INBOUND(可降档), 售后DONE, 订单CLOSED")
    void recheckResale() {
        when(afterSaleMapper.selectById(5L)).thenReturn(pendingReturn());
        when(bookItemService.recheckResale(11L, "P7")).thenReturn(true);
        AfterSaleDTO.RecheckRequest req = new AfterSaleDTO.RecheckRequest();
        req.setResult("RESALE");
        req.setConditionGrade("P7");

        shippingService.recheck(5L, req, 9L);

        verify(bookItemService).recheckResale(11L, "P7");
        ArgumentCaptor<AfterSale> captor = ArgumentCaptor.forClass(AfterSale.class);
        verify(afterSaleMapper).updateById(captor.capture());
        assertEquals("RESALE", captor.getValue().getRecheckResult());
        assertEquals("DONE", captor.getValue().getStatus());
    }

    @Test
    @DisplayName("质检 SCRAP → 报废 + LOSS流水")
    void recheckScrap() {
        when(afterSaleMapper.selectById(5L)).thenReturn(pendingReturn());
        when(bookItemService.recheckScrap(11L)).thenReturn(true);
        AfterSaleDTO.RecheckRequest req = new AfterSaleDTO.RecheckRequest();
        req.setResult("SCRAP");

        shippingService.recheck(5L, req, 9L);

        verify(bookItemService).recheckScrap(11L);
        verify(stockLogService).record(eq("TS-11"), eq(StockAction.LOSS), any(), any(), eq(9L), any());
    }
}
