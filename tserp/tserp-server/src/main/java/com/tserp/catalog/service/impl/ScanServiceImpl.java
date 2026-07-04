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
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class ScanServiceImpl implements ScanService {

    private final BookCatalogService catalogService;
    private final PriceService priceService;
    private final StockQueryService stockQueryService;

    @Override
    public ScanVO scan(ScanRequest req) {
        if ("ITEM".equalsIgnoreCase(req.getType())) {
            // 图书实例码查询在 T2.4 (/api/pda/item/{itemCode}) 实现
            throw new BizException(ErrorCode.PARAM_ERROR, "实例码查询暂未开放，请扫 ISBN");
        }
        String isbn13 = IsbnUtil.normalize(req.getCode());

        Optional<BookCatalog> catalog = catalogService.matchByIsbn(isbn13);
        if (catalog.isEmpty()) {
            // 全未命中：已入待建档队列，转人工（价格照常走读路径，便于建档后直接可用）
            return ScanVO.builder()
                    .priceInfo(priceService.getPriceInfo(isbn13).orElse(null))
                    .suggestion(ScanSuggestion.MANUAL)
                    .inStockCount(stockQueryService.countInStockByGrade(isbn13))
                    .build();
        }

        BookCatalog c = catalog.get();
        ScanSuggestion suggestion = CatalogStatus.BLACKLIST.getCode().equals(c.getStatus())
                ? ScanSuggestion.REJECT
                // 定价引擎未接入(T1.3)前，命中书目一律转人工判断
                : ScanSuggestion.MANUAL;

        return ScanVO.builder()
                .catalog(toVO(c))
                // 读路径：Redis→快照→异步入队；未命中为 null，PDA 下拉重查
                .priceInfo(priceService.getPriceInfo(isbn13).orElse(null))
                .refPrice(null)    // T1.3 PricingEngine 接入
                .buyPrice(null)
                .suggestion(suggestion)
                .inStockCount(stockQueryService.countInStockByGrade(isbn13))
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
