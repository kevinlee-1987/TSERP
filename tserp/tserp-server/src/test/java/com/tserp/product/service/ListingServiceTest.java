package com.tserp.product.service;

import com.tserp.api.dto.listing.ListingVO;
import com.tserp.api.dto.listing.PublishRequest;
import com.tserp.api.enums.ListingStatus;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.ChannelAdapter;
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
    private ChannelAdapter kongfzAdapter;

    @Mock
    private ChannelAdapter pddAdapter;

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
        when(channelGateway.adapter("KONGFZ")).thenReturn(kongfzAdapter);
        when(channelGateway.adapter("PDD")).thenReturn(pddAdapter);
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

    @Test
    @DisplayName("AC3: 入库自动补货 → 各渠道收到 updateStock(新在库数), SOLD_OUT 恢复 ON_SALE")
    void replenishUpdatesAllChannels() {
        Listing onSale = new Listing();
        onSale.setId(1L);
        onSale.setChannel("KONGFZ");
        onSale.setChannelItemId("K-1");
        onSale.setStatus(ListingStatus.ON_SALE.name());
        Listing soldOut = new Listing();
        soldOut.setId(2L);
        soldOut.setChannel("PDD");
        soldOut.setChannelItemId("P-1");
        soldOut.setStatus(ListingStatus.SOLD_OUT.name());
        when(listingMapper.selectList(any())).thenReturn(List.of(onSale, soldOut));
        when(stockQueryService.countInStockByGrade(ISBN)).thenReturn(Map.of("P9", 4));

        int touched = listingService.onItemInStock(ISBN, "P9");

        assertEquals(2, touched);
        verify(kongfzAdapter).updateStock("K-1", 4);
        verify(pddAdapter).updateStock("P-1", 4);
        // SOLD_OUT 自动恢复上架
        ArgumentCaptor<Listing> captor = ArgumentCaptor.forClass(Listing.class);
        verify(listingMapper, org.mockito.Mockito.times(2)).updateById(captor.capture());
        Listing updatedPdd = captor.getAllValues().stream()
                .filter(l -> "PDD".equals(l.getChannel())).findFirst().orElseThrow();
        assertEquals(ListingStatus.ON_SALE.name(), updatedPdd.getStatus());
        assertEquals(4, updatedPdd.getQty());
    }

    @Test
    @DisplayName("无链接的组合: 补货不动作(留在待上架队列)")
    void replenishNoListingNoop() {
        when(listingMapper.selectList(any())).thenReturn(List.of());

        assertEquals(0, listingService.onItemInStock(ISBN, "P9"));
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
