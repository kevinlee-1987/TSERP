package com.tserp.wms.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wms.StockAggVO;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.wms.mapper.BookItemMapper;
import com.tserp.wms.mapper.LocationMapper;
import com.tserp.wms.mapper.StockLogMapper;
import com.tserp.wms.service.impl.StockViewServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;

/**
 * 库存聚合视图（SQL GROUP BY 版）：VO 映射 + BigDecimal/Long 归一 + (isbn,品相) 库位分布匹配
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class StockViewAggregateTest {

    @Mock
    private BookItemMapper bookItemMapper;
    @Mock
    private LocationMapper locationMapper;
    @Mock
    private StockLogMapper stockLogMapper;
    @Mock
    private StockLogService stockLogService;
    @Mock
    private BookCatalogService catalogService;

    private StockViewServiceImpl service() {
        return new StockViewServiceImpl(bookItemMapper, locationMapper, stockLogMapper, stockLogService, catalogService);
    }

    @Test
    @DisplayName("聚合分页: 计数归一(BigDecimal/Long)、按(isbn,品相)匹配库位分布、total 取组数")
    void aggregatePageMapsSqlResult() {
        // 聚合行：inStockCount 用 BigDecimal（SUM 返回），lockedCount 用 Long（模拟不同 JDBC 类型）
        when(bookItemMapper.aggregatePage(eq("978A"), any(Long.class), any(Long.class))).thenReturn(List.of(
                Map.of("isbn13", "978A", "conditionGrade", "P9", "inStockCount", new BigDecimal("3"), "lockedCount", 1L)));
        when(bookItemMapper.aggregateGroupCount("978A")).thenReturn(5L);
        when(bookItemMapper.locationDist(List.of("978A"))).thenReturn(List.of(
                Map.of("isbn13", "978A", "conditionGrade", "P9", "locationCode", "A-01", "cnt", new BigDecimal("2")),
                // 同 ISBN 不同品相的分布，应被 (isbn,品相) 匹配过滤掉
                Map.of("isbn13", "978A", "conditionGrade", "P8", "locationCode", "B-02", "cnt", 9L)));
        when(catalogService.matchTitleOnly("978A")).thenReturn(Optional.of("测试书名"));

        PageVO<StockAggVO> page = service().aggregatePage(1, 20, "978A");

        assertEquals(5L, page.getTotal());
        assertEquals(1, page.getRecords().size());
        StockAggVO row = page.getRecords().get(0);
        assertEquals(3L, row.getInStockCount());
        assertEquals(1L, row.getLockedCount());
        assertEquals("测试书名", row.getTitle());
        assertEquals(1, row.getLocationDist().size());
        assertEquals("A-01", row.getLocationDist().get(0).getLocationCode());
        assertEquals(2L, row.getLocationDist().get(0).getCount());
    }

    @Test
    @DisplayName("聚合分页: 空 keyword 传 null，无数据返回空页")
    void aggregatePageEmpty() {
        when(bookItemMapper.aggregatePage(eq(null), any(Long.class), any(Long.class))).thenReturn(List.of());
        when(bookItemMapper.aggregateGroupCount(null)).thenReturn(0L);

        PageVO<StockAggVO> page = service().aggregatePage(1, 20, "  ");

        assertEquals(0L, page.getTotal());
        assertTrue(page.getRecords().isEmpty());
    }
}
