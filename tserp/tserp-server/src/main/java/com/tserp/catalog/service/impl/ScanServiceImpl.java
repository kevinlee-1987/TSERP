package com.tserp.catalog.service.impl;

import com.tserp.api.dto.scan.CatalogVO;
import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.api.dto.scan.ScanRequest;
import com.tserp.api.dto.scan.ScanVO;
import com.tserp.api.enums.ScanSuggestion;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.catalog.service.ScanService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.util.IsbnUtil;
import com.tserp.pricing.engine.PricingEngine;
import com.tserp.pricing.engine.PricingResult;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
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
    private final PricingEngine pricingEngine;

    /** 扫码时品相未定，参考价按基准品相计算（入库时按实际品相重算） */
    @Value("${tserp.pricing.scan-default-grade:P9}")
    private String scanDefaultGrade;

    @Override
    public ScanVO scan(ScanRequest req) {
        if ("ITEM".equalsIgnoreCase(req.getType())) {
            // 图书实例码查询在 T2.4 (/api/pda/item/{itemCode}) 实现
            throw new BizException(ErrorCode.PARAM_ERROR, "实例码查询暂未开放，请扫 ISBN");
        }
        String isbn13 = IsbnUtil.normalize(req.getCode());

        // 价格读路径：Redis→快照→异步入队；未命中为 null，PDA 下拉重查
        PriceInfoVO priceInfo = priceService.getPriceInfo(isbn13).orElse(null);

        Optional<BookCatalog> catalog = catalogService.matchByIsbn(isbn13);
        if (catalog.isEmpty()) {
            // 全未命中：已入待建档队列，转人工
            return ScanVO.builder()
                    .priceInfo(priceInfo)
                    .suggestion(ScanSuggestion.MANUAL)
                    .inStockCount(stockQueryService.countInStockByGrade(isbn13))
                    .build();
        }

        BookCatalog c = catalog.get();
        PricingResult pricing = pricingEngine.evaluate(
                isbn13, c.getStatus(), c.getOrigPrice(), scanDefaultGrade, priceInfo);

        return ScanVO.builder()
                .catalog(toVO(c))
                .priceInfo(priceInfo)
                .refPrice(pricing.getRefPrice())
                .buyPrice(pricing.getBuyPrice())
                .suggestion(pricing.getSuggestion())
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
