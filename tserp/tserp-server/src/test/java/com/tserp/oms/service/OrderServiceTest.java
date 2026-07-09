package com.tserp.oms.service;

import com.tserp.api.enums.ListingMode;
import com.tserp.api.enums.OrderStatus;
import com.tserp.api.enums.StockAction;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.ChannelOrderDTO;
import com.tserp.common.exception.BizException;
import com.tserp.oms.entity.Order;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.oms.mapper.OrderMapper;
import com.tserp.oms.service.impl.OrderServiceImpl;
import com.tserp.product.entity.Listing;
import com.tserp.product.service.ListingService;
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
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T4.1 AC：Mock 渠道订单 → 自动锁定 book_item（SINGLE/AGGR FIFO/幂等/超卖分支）
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class OrderServiceTest {

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private OrderItemMapper orderItemMapper;

    @Mock
    private ListingService listingService;

    @Mock
    private BookItemService bookItemService;

    @Mock
    private StockLogService stockLogService;

    @Mock
    private BookCatalogService catalogService;

    @Mock
    private org.redisson.api.RedissonClient redissonClient;

    @Mock
    private org.redisson.api.RLock rLock;

    @Mock
    private com.tserp.product.sync.StockSyncPublisher stockSyncPublisher;

    @Mock
    private com.tserp.infra.alert.AlertService alertService;

    @Mock
    private com.tserp.oms.recipient.RecipientGateway recipientGateway;

    @InjectMocks
    private OrderServiceImpl orderService;

    private Listing aggrListing() {
        Listing listing = new Listing();
        listing.setId(10L);
        listing.setMode(ListingMode.AGGR.name());
        listing.setIsbn13("9787020002207");
        listing.setConditionGrade("P9");
        listing.setChannel("KONGFZ");
        listing.setShopId(1L);
        listing.setChannelItemId("K-1");
        return listing;
    }

    private BookItem item(long id, String code) {
        BookItem item = new BookItem();
        item.setId(id);
        item.setItemCode(code);
        return item;
    }

    private ChannelOrderDTO dto() {
        return ChannelOrderDTO.builder()
                .channelOrderNo("MO123").channelItemId("K-1").qty(1)
                .price(new BigDecimal("43.00")).paidAt(LocalDateTime.now())
                .buyerNick("buyer").build();
    }

    @BeforeEach
    void setUp() {
        when(orderMapper.selectCount(any())).thenReturn(0L);
        when(listingService.findByChannelItemId("K-1")).thenReturn(Optional.of(aggrListing()));
        when(redissonClient.getLock(org.mockito.ArgumentMatchers.anyString())).thenReturn(rLock);
    }

    @Test
    @DisplayName("AC: AGGR 出单 FIFO 锁定最早入库册, 建单 WAIT_SHIP + LOCK 流水")
    void aggrFifoLock() {
        when(bookItemService.listInStockFifo("9787020002207", "P9"))
                .thenReturn(List.of(item(1L, "TS-A"), item(2L, "TS-B")));
        when(bookItemService.tryLock(1L)).thenReturn(true);

        orderService.ingest("KONGFZ", dto());

        verify(bookItemService).tryLock(1L);
        verify(bookItemService, never()).tryLock(2L);
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).insert(orderCaptor.capture());
        assertEquals(OrderStatus.WAIT_SHIP.name(), orderCaptor.getValue().getStatus());
        ArgumentCaptor<OrderItem> itemCaptor = ArgumentCaptor.forClass(OrderItem.class);
        verify(orderItemMapper).insert(itemCaptor.capture());
        assertEquals(1L, itemCaptor.getValue().getBookItemId());
        verify(stockLogService).record(eq("TS-A"), eq(StockAction.LOCK), any(), any(), any(), eq("ORDER:MO123"));
        // Redisson 分配锁包裹 FIFO + 出单后发跨渠道同步事件（avail 由消费端重算）
        verify(rLock).lock(eq(10L), eq(java.util.concurrent.TimeUnit.SECONDS));
        verify(rLock).unlock();
        verify(stockSyncPublisher).publishAggrSync(eq("9787020002207"), eq("P9"));
    }

    @Test
    @DisplayName("FIFO 首册被并发锁走 → 顺延锁下一册")
    void aggrFifoSkipsLockedItem() {
        when(bookItemService.listInStockFifo(any(), any()))
                .thenReturn(List.of(item(1L, "TS-A"), item(2L, "TS-B")));
        when(bookItemService.tryLock(1L)).thenReturn(false);
        when(bookItemService.tryLock(2L)).thenReturn(true);

        orderService.ingest("KONGFZ", dto());

        verify(stockLogService).record(eq("TS-B"), eq(StockAction.LOCK), any(), any(), any(), any());
    }

    @Test
    @DisplayName("SINGLE 出单锁定指定册")
    void singleLocksBoundItem() {
        Listing single = aggrListing();
        single.setMode(ListingMode.SINGLE.name());
        single.setBookItemId(7L);
        when(listingService.findByChannelItemId("K-1")).thenReturn(Optional.of(single));
        when(bookItemService.findById(7L)).thenReturn(Optional.of(item(7L, "TS-S")));
        when(bookItemService.tryLock(7L)).thenReturn(true);

        orderService.ingest("KONGFZ", dto());

        verify(bookItemService).tryLock(7L);
        verify(stockLogService).record(eq("TS-S"), eq(StockAction.LOCK), any(), any(), any(), any());
        // SINGLE 售出 → 发 SINGLE_SOLD 事件（他渠道下架由消费端处理）
        verify(stockSyncPublisher).publishSingleSold(10L);
    }

    @Test
    @DisplayName("重复渠道单号 → 幂等跳过, 不锁库存")
    void duplicateOrderSkipped() {
        when(orderMapper.selectCount(any())).thenReturn(1L);

        assertNull(orderService.ingest("KONGFZ", dto()));
        verify(bookItemService, never()).tryLock(anyLong());
        verify(orderMapper, never()).insert(any(Order.class));
    }

    @Test
    @DisplayName("AC: 无可锁库存(超卖) → 订单 REFUNDING 进异常队列, 且发同步事件强制校准全渠道")
    void oversoldMarksRefunding() {
        when(bookItemService.listInStockFifo(any(), any())).thenReturn(List.of());

        orderService.ingest("KONGFZ", dto());

        ArgumentCaptor<Order> captor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).insert(captor.capture());
        assertEquals(OrderStatus.REFUNDING.name(), captor.getValue().getStatus());
        verify(orderItemMapper, never()).insert(any(OrderItem.class));
        verify(stockSyncPublisher).publishAggrSync(any(), any());
    }

    @Test
    @DisplayName("平台商品未关联链接 → 报错")
    void unknownChannelItemRejected() {
        when(listingService.findByChannelItemId("K-1")).thenReturn(Optional.empty());

        assertThrows(BizException.class, () -> orderService.ingest("KONGFZ", dto()));
    }
}
