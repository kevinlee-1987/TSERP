package com.tserp.product.service;

import com.tserp.api.dto.listing.ListingVO;
import com.tserp.api.dto.listing.PublishRequest;
import com.tserp.api.enums.ListingStatus;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.MockChannelAdapter;
import com.tserp.channel.adapter.PublishCommand;
import com.tserp.channel.adapter.PublishResult;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.product.entity.Listing;
import com.tserp.product.mapper.ListingMapper;
import com.tserp.product.service.impl.ListingServiceImpl;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockQueryService;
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
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T3.1 AC：AGGR qty=在库数 / 重复发布拦截 / 入库自动补货 updateStock
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ListingServiceTest {

    private static final String ISBN = "9787020002207";

    @Mock
    private ListingMapper listingMapper;

    @Mock
    private ChannelGateway channelGateway;

    @Mock
    private BookCatalogService catalogService;

    @Mock
    private StockQueryService stockQueryService;

    @Mock
    private BookItemService bookItemService;

    @Mock
    private com.tserp.infra.alert.AlertService alertService;

    @Mock
    private com.tserp.system.service.OperationLogService operationLogService;

    @Mock
    private MockChannelAdapter kongfzAdapter;

    @Mock
    private MockChannelAdapter pddAdapter;

    @InjectMocks
    private ListingServiceImpl listingService;

    @BeforeEach
    void setUp() {
        org.springframework.test.util.ReflectionTestUtils.setField(
                listingService, "singlePriceThreshold", new BigDecimal("50"));

        ChannelShop kongfzShop = new ChannelShop();
        kongfzShop.setId(1L);
        kongfzShop.setChannel("KONGFZ");
        ChannelShop pddShop = new ChannelShop();
        pddShop.setId(2L);
        pddShop.setChannel("PDD");
        when(channelGateway.enabledShop("KONGFZ")).thenReturn(Optional.of(kongfzShop));
        when(channelGateway.enabledShop("PDD")).thenReturn(Optional.of(pddShop));
        when(channelGateway.product("KONGFZ")).thenReturn(kongfzAdapter);
        when(channelGateway.stock("KONGFZ")).thenReturn(kongfzAdapter);
        when(channelGateway.product("PDD")).thenReturn(pddAdapter);
        when(channelGateway.stock("PDD")).thenReturn(pddAdapter);
        when(kongfzAdapter.publish(any())).thenReturn(
                PublishResult.builder().success(true).channelItemId("K-1").build());
        when(pddAdapter.publish(any())).thenReturn(
                PublishResult.builder().success(true).channelItemId("P-1").build());

        BookCatalog catalog = new BookCatalog();
        catalog.setIsbn13(ISBN);
        catalog.setTitle("红楼梦");
        catalog.setAuthor("曹雪芹");
        when(catalogService.matchByIsbn(ISBN)).thenReturn(Optional.of(catalog));
        when(stockQueryService.countInStockByGrade(ISBN)).thenReturn(Map.of("P9", 3));
    }

    private PublishRequest aggrReq(List<String> channels) {
        PublishRequest req = new PublishRequest();
        req.setMode("AGGR");
        req.setIsbn13(ISBN);
        req.setConditionGrade("P9");
        req.setChannels(channels);
        req.setPrice(new BigDecimal("43.00"));
        return req;
    }

    @Test
    @DisplayName("AC1: 发布 AGGR 链接 qty=在库数, 双渠道各一条 ON_SALE")
    void publishAggrQtyEqualsInStock() {
        when(listingMapper.selectCount(any())).thenReturn(0L);

        List<ListingVO> result = listingService.publish(aggrReq(List.of("KONGFZ", "PDD")));

        assertEquals(2, result.size());
        result.forEach(vo -> {
            assertEquals(3, vo.getQty());
            assertEquals(ListingStatus.ON_SALE.name(), vo.getStatus());
        });
        ArgumentCaptor<PublishCommand> captor = ArgumentCaptor.forClass(PublishCommand.class);
        verify(kongfzAdapter).publish(captor.capture());
        assertEquals(3, captor.getValue().getQty());
        verify(pddAdapter).publish(any());
        // 标题模板默认渲染
        ArgumentCaptor<Listing> insertCaptor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper, org.mockito.Mockito.times(2)).insert(insertCaptor.capture());
        assertEquals("红楼梦 九品 二手正版", insertCaptor.getValue().getTitle());
    }

    @Test
    @DisplayName("AC2: 同渠道同 ISBN+品相 重复发布被 Service 层拦截")
    void duplicateAggrRejected() {
        when(listingMapper.selectCount(any())).thenReturn(1L);

        assertThrows(BizException.class,
                () -> listingService.publish(aggrReq(List.of("KONGFZ"))));
        verify(kongfzAdapter, never()).publish(any());
        verify(listingMapper, never()).insert(any(Listing.class));
    }

    private Listing syncListing(long id, String channel, String channelItemId, ListingStatus status) {
        Listing listing = new Listing();
        listing.setId(id);
        listing.setChannel(channel);
        listing.setChannelItemId(channelItemId);
        listing.setStatus(status.name());
        return listing;
    }

    @Test
    @DisplayName("AC3: 补货同步 avail>0 → 各渠道 updateStock, SOLD_OUT 恢复 ON_SALE")
    void syncChannelsReplenish() {
        when(listingMapper.selectList(any())).thenReturn(List.of(
                syncListing(1L, "KONGFZ", "K-1", ListingStatus.ON_SALE),
                syncListing(2L, "PDD", "P-1", ListingStatus.SOLD_OUT)));

        int touched = listingService.syncChannels(ISBN, "P9", 4);

        assertEquals(2, touched);
        verify(kongfzAdapter).updateStock("K-1", 4);
        verify(pddAdapter).updateStock("P-1", 4);
        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        Listing updatedPdd = captor.getAllValues().stream()
                .filter(l -> "PDD".equals(l.getChannel())).findFirst().orElseThrow();
        assertEquals(ListingStatus.ON_SALE.name(), updatedPdd.getStatus());
        assertEquals(4, updatedPdd.getQty());
    }

    @Test
    @DisplayName("T4.2: 售罄 avail=0 → 各渠道 offShelf 且置 SOLD_OUT（售罄才下架）")
    void syncChannelsSoldOut() {
        when(listingMapper.selectList(any())).thenReturn(List.of(
                syncListing(1L, "KONGFZ", "K-1", ListingStatus.ON_SALE),
                syncListing(2L, "PDD", "P-1", ListingStatus.ON_SALE)));

        listingService.syncChannels(ISBN, "P9", 0);

        verify(kongfzAdapter).offShelf("K-1");
        verify(pddAdapter).offShelf("P-1");
        verify(kongfzAdapter, never()).updateStock(anyString(), org.mockito.ArgumentMatchers.anyInt());
        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        captor.getAllValues().forEach(l ->
                assertEquals(ListingStatus.SOLD_OUT.name(), l.getStatus()));
    }

    @Test
    @DisplayName("T4.2: 渠道重试3次(指数退避), 前2次失败第3次成功 → 状态正常")
    void syncRetrySucceedsOnThirdAttempt() {
        when(listingMapper.selectList(any())).thenReturn(List.of(
                syncListing(1L, "KONGFZ", "K-1", ListingStatus.ON_SALE)));
        org.mockito.Mockito.doThrow(new RuntimeException("timeout"))
                .doThrow(new RuntimeException("timeout"))
                .doNothing()
                .when(kongfzAdapter).updateStock("K-1", 2);

        listingService.syncChannels(ISBN, "P9", 2);

        verify(kongfzAdapter, org.mockito.Mockito.times(3)).updateStock("K-1", 2);
        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper).updateById(captor.capture());
        assertEquals(ListingStatus.ON_SALE.name(), captor.getValue().getStatus());
        verify(alertService, never()).alert(anyString(), anyString());
    }

    @Test
    @DisplayName("AC: 重试3次全失败 → listing=FAILED + 告警")
    void syncTerminalFailureAlerts() {
        when(listingMapper.selectList(any())).thenReturn(List.of(
                syncListing(1L, "KONGFZ", "K-1", ListingStatus.ON_SALE)));
        org.mockito.Mockito.doThrow(new RuntimeException("channel down"))
                .when(kongfzAdapter).updateStock("K-1", 2);

        listingService.syncChannels(ISBN, "P9", 2);

        verify(kongfzAdapter, org.mockito.Mockito.times(3)).updateStock("K-1", 2);
        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper).updateById(captor.capture());
        assertEquals(ListingStatus.FAILED.name(), captor.getValue().getStatus());
        verify(alertService).alert(anyString(), anyString());
    }

    @Test
    @DisplayName("T4.2: SINGLE 售出 → 售出渠道 SOLD_OUT, 其余渠道同册链接 offShelf")
    void singleSoldOffShelvesOthers() {
        Listing sold = syncListing(1L, "KONGFZ", "K-1", ListingStatus.ON_SALE);
        sold.setBookItemId(7L);
        Listing other = syncListing(2L, "PDD", "P-1", ListingStatus.ON_SALE);
        other.setBookItemId(7L);
        when(listingMapper.selectById(1L)).thenReturn(sold);
        when(listingMapper.selectList(any())).thenReturn(List.of(other));

        listingService.onSingleSold(1L);

        verify(pddAdapter).offShelf("P-1");
        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        assertEquals(ListingStatus.SOLD_OUT.name(), captor.getAllValues().get(0).getStatus());
        assertEquals(ListingStatus.OFF_SHELF.name(), captor.getAllValues().get(1).getStatus());
    }

    @Test
    @DisplayName("无链接的组合: 同步不动作(留在待上架队列)")
    void syncNoListingNoop() {
        when(listingMapper.selectList(any())).thenReturn(List.of());

        assertEquals(0, listingService.syncChannels(ISBN, "P9", 4));
        verify(kongfzAdapter, never()).updateStock(anyString(), org.mockito.ArgumentMatchers.anyInt());
    }

    @Test
    @DisplayName("零库存组合不能发布 AGGR")
    void publishZeroStockRejected() {
        when(stockQueryService.countInStockByGrade(ISBN)).thenReturn(Map.of());

        assertThrows(BizException.class,
                () -> listingService.publish(aggrReq(List.of("KONGFZ"))));
    }

    @Test
    @DisplayName("单渠道适配器异常 → 该渠道 FAILED, 不影响其他渠道")
    void adapterFailureIsolated() {
        when(listingMapper.selectCount(any())).thenReturn(0L);
        when(kongfzAdapter.publish(any())).thenThrow(new RuntimeException("channel down"));

        List<ListingVO> result = listingService.publish(aggrReq(List.of("KONGFZ", "PDD")));

        assertEquals(2, result.size());
        assertEquals(ListingStatus.FAILED.name(), result.get(0).getStatus());
        assertEquals(ListingStatus.ON_SALE.name(), result.get(1).getStatus());
    }
}
