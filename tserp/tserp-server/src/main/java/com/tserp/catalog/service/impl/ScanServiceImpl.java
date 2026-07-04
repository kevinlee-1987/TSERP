package com.tserp.catalog.service.impl;

import com.tserp.api.dto.scan.CatalogVO;
import com.tserp.api.dto.scan.ScanRequest;
import com.tserp.api.dto.scan.ScanVO;
import com.tserp.api.enums.CatalogStatus;
import com.tserp.api.enums.ScanSuggestion;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.catalog.service.ScanService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.util.IsbnUtil;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Map;
import java.util.Optional;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class ScanServiceImpl implements ScanService {

    private final BookCatalogService catalogService;

    @Override
    public ScanVO scan(ScanRequest req) {
        if ("ITEM".equalsIgnoreCase(req.getType())) {
            // 图书实例码查询在 T2.4 (/api/pda/item/{itemCode}) 实现
            throw new BizException(ErrorCode.PARAM_ERROR, "实例码查询暂未开放，请扫 ISBN");
        }
        String isbn13 = IsbnUtil.normalize(req.getCode());

        Optional<BookCatalog> catalog = catalogService.matchByIsbn(isbn13);
        if (catalog.isEmpty()) {
            // 全未命中：已入待建档队列，转人工
            return ScanVO.builder()
                    .suggestion(ScanSuggestion.MANUAL)
                    .inStockCount(Map.of())
                    .build();
        }

        BookCatalog c = catalog.get();
        ScanSuggestion suggestion = CatalogStatus.BLACKLIST.getCode().equals(c.getStatus())
                ? ScanSuggestion.REJECT
                // 价格快照与定价引擎未接入(T1.2/T1.3)前，命中书目一律转人工判断
                : ScanSuggestion.MANUAL;

        return ScanVO.builder()
                .catalog(toVO(c))
                .priceInfo(null)   // T1.2 PriceSourceProvider 链接入
                .refPrice(null)    // T1.3 PricingEngine 接入
                .buyPrice(null)
                .suggestion(suggestion)
                .inStockCount(Map.of())  // T2.4 库存聚合视图接入
                .build();
    }

    private CatalogVO toVO(BookCatalog c) {
        return CatalogVO.builder()
                .id(c.getId()).isbn13(c.getIsbn13()).title(c.getTitle()).subtitle(c.getSubtitle())
                .author(c.getAuthor()).translator(c.getTranslator()).publisher(c.getPublisher())
                .edition(c.getEdition()).impression(c.getImpression()).pubYear(c.getPubYear())
                .format(c.getFormat()).binding(c.getBinding()).pages(c.getPages())
                .origPrice(c.getOrigPrice()).coverUrl(c.getCoverUrl()).summary(c.getSummary())
                .source(c.getSource()).status(c.getStatus())
                .build();
    }
}
