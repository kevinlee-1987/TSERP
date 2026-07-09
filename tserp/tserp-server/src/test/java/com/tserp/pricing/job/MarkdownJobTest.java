package com.tserp.pricing.job;

import com.tserp.api.enums.ListingStatus;
import com.tserp.channel.adapter.spi.ProductAdapter;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.product.entity.Listing;
import com.tserp.product.mapper.ListingMapper;
import com.tserp.product.service.impl.ListingServiceImpl;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.StockQueryService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T5.4：滞销降价——库龄匹配降价档、参考价折扣、渠道调价
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MarkdownJobTest {

    @Mock
    private ListingMapper listingMapper;

    @Mock
    private ChannelGateway channelGateway;

    @Mock
    private com.tserp.catalog.service.BookCatalogService catalogService;

    @Mock
    private StockQueryService stockQueryService;

    @Mock
    private com.tserp.wms.service.BookItemService bookItemService;

    @Mock
    private com.tserp.infra.alert.AlertService alertService;

    @Mock
    private com.tserp.system.service.OperationLogService operationLogService;

    @Mock
    private ProductAdapter adapter;

    @InjectMocks
    private ListingServiceImpl listingService;

    /** 降价档: ≥90天7折, ≥60天9折（按 ageDays 降序） */
    private final List<MarkdownJob.MarkdownTier> tiers = List.of(
            new MarkdownJob.MarkdownTier(90, new BigDecimal("0.70")),
            new MarkdownJob.MarkdownTier(60, new BigDecimal("0.90")));

    private Listing onSale(long id, String isbn, String grade, String price) {
        Listing listing = new Listing();
        listing.setId(id);
        listing.setMode("AGGR");
        listing.setIsbn13(isbn);
        listing.setConditionGrade(grade);
        listing.setChannel("KONGFZ");
        listing.setChannelItemId("K-" + id);
        listing.setStatus(ListingStatus.ON_SALE.name());
        listing.setPrice(new BigDecimal(price));
        return listing;
    }

    private BookItem stockItem(String isbn, String grade, int ageDays, String refPrice) {
        BookItem item = new BookItem();
        item.setIsbn13(isbn);
        item.setConditionGrade(grade);
        item.setInboundAt(LocalDateTime.now().minusDays(ageDays));
        item.setRefPrice(new BigDecimal(refPrice));
        item.setStatus("IN_STOCK");
        return item;
    }

    @BeforeEach
    void setUp() {
        when(channelGateway.product("KONGFZ")).thenReturn(adapter);
    }

    @Test
    @DisplayName("库龄70天命中≥60档: 新价=参考价×0.9, 渠道 updatePrice")
    void markdownAppliesMatchingTier() {
        when(listingMapper.selectList(any())).thenReturn(List.of(onSale(1, "A", "P9", "50.00")));
        when(stockQueryService.listInStockItems()).thenReturn(List.of(stockItem("A", "P9", 70, "50.00")));

        int affected = listingService.applyMarkdown(tiers);

        assertEquals(1, affected);
        verify(adapter).updatePrice("K-1", new BigDecimal("45.00"));
    }

    @Test
    @DisplayName("库龄100天命中≥90档(取最深档): 参考价×0.7")
    void markdownPicksDeepestTier() {
        when(listingMapper.selectList(any())).thenReturn(List.of(onSale(1, "A", "P9", "50.00")));
        when(stockQueryService.listInStockItems()).thenReturn(List.of(
                stockItem("A", "P9", 100, "50.00"),
                stockItem("A", "P9", 10, "50.00")));   // 组内最老册决定档位

        listingService.applyMarkdown(tiers);

        verify(adapter).updatePrice("K-1", new BigDecimal("35.00"));
    }

    @Test
    @DisplayName("库龄不足最低档 → 不降价; 价格已到位 → 防复利; 目标价高于现价 → 只降不升")
    void markdownSkipsYoungAndAlreadyDiscounted() {
        when(listingMapper.selectList(any())).thenReturn(List.of(
                onSale(1, "A", "P9", "50.00"),
                onSale(2, "B", "P8", "45.00"),
                onSale(3, "C", "P7", "30.00")));
        when(stockQueryService.listInStockItems()).thenReturn(List.of(
                stockItem("A", "P9", 30, "50.00"),      // 30天 < 60 不降
                stockItem("B", "P8", 70, "50.00"),      // 70天 → 45.00 已是目标价
                stockItem("C", "P7", 95, "50.00")));    // 目标 35 > 现价 30, 只降不升

        int affected = listingService.applyMarkdown(tiers);

        assertEquals(0, affected);
        verify(adapter, never()).updatePrice(anyString(), any());
    }
}
