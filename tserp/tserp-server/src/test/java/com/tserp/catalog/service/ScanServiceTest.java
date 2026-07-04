package com.tserp.catalog.service;

import com.tserp.api.dto.scan.ScanRequest;
import com.tserp.api.dto.scan.ScanVO;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.api.enums.ScanSuggestion;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.impl.ScanServiceImpl;
import com.tserp.common.exception.BizException;
import com.tserp.pricing.engine.PricingEngine;
import com.tserp.pricing.engine.PricingResult;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.service.StockQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;

/**
 * scan 编排层：建议生成与 ISBN 归一化
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ScanServiceTest {

    @Mock
    private BookCatalogService catalogService;

    @Mock
    private PriceService priceService;

    @Mock
    private StockQueryService stockQueryService;

    @Mock
    private PricingEngine pricingEngine;

    @InjectMocks
    private ScanServiceImpl scanService;

    private ScanRequest req(String code) {
        ScanRequest r = new ScanRequest();
        r.setCode(code);
        return r;
    }

    @Test
    @DisplayName("命中正常书目 → 返回书目与定价引擎结果")
    void hitNormal() {
        BookCatalog c = new BookCatalog();
        c.setIsbn13("9787020002207");
        c.setTitle("红楼梦");
        c.setStatus(CatalogStatus.NORMAL.getCode());
        when(catalogService.matchByIsbn("9787020002207")).thenReturn(Optional.of(c));
        when(pricingEngine.evaluate(any(), any(), any(), any(), any())).thenReturn(
                PricingResult.builder()
                        .refPrice(new java.math.BigDecimal("20.00"))
                        .buyPrice(new java.math.BigDecimal("6.00"))
                        .suggestion(ScanSuggestion.BUY).build());

        ScanVO vo = scanService.scan(req("9787020002207"));

        assertNotNull(vo.getCatalog());
        assertEquals("红楼梦", vo.getCatalog().getTitle());
        assertEquals(ScanSuggestion.BUY, vo.getSuggestion());
        assertEquals(new java.math.BigDecimal("20.00"), vo.getRefPrice());
    }

    @Test
    @DisplayName("命中黑名单书目 → 引擎判 REJECT 透传")
    void hitBlacklist() {
        BookCatalog c = new BookCatalog();
        c.setIsbn13("9787020002207");
        c.setStatus(CatalogStatus.BLACKLIST.getCode());
        when(catalogService.matchByIsbn(any())).thenReturn(Optional.of(c));
        when(pricingEngine.evaluate(any(), any(), any(), any(), any())).thenReturn(
                PricingResult.builder().suggestion(ScanSuggestion.REJECT).build());

        assertEquals(ScanSuggestion.REJECT, scanService.scan(req("9787020002207")).getSuggestion());
    }

    @Test
    @DisplayName("全未命中 → catalog=null, suggestion=MANUAL")
    void miss() {
        when(catalogService.matchByIsbn(any())).thenReturn(Optional.empty());

        ScanVO vo = scanService.scan(req("9787020002207"));

        assertNull(vo.getCatalog());
        assertEquals(ScanSuggestion.MANUAL, vo.getSuggestion());
    }

    @Test
    @DisplayName("ISBN-10 自动转 13 后匹配; 非法 ISBN 抛参数错误")
    void isbnNormalize() {
        when(catalogService.matchByIsbn("9787020002207")).thenReturn(Optional.empty());
        // 7020002203 是 9787020002207 对应的 ISBN-10
        scanService.scan(req("7-02-000220-3"));

        assertThrows(BizException.class, () -> scanService.scan(req("12345")));
        assertThrows(BizException.class, () -> scanService.scan(req("9787020002208")));
    }
}
