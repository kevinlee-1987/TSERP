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
import com.tserp.system.service.MessageService;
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
    private final MessageService messageService;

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

        // 高价书：除 PDA 横幅外，写入消息中心供后台跟进（按 ISBN 24h 去重，PRD 3.6）
        if (pricing.getSuggestion() == ScanSuggestion.RARE) {
            notifyRare(c, pricing, priceInfo);
        }

        return ScanVO.builder()
                .catalog(toVO(c))
                .priceInfo(priceInfo)
                .refPrice(pricing.getRefPrice())
                .buyPrice(pricing.getBuyPrice())
                .suggestion(pricing.getSuggestion())
                .inStockCount(stockQueryService.countInStockByGrade(isbn13))
                .build();
    }

    /** 高价书写消息中心：title 含 ISBN 以支撑 24h 去重，detail 汇总在售/中位价/参考价 */
    private void notifyRare(BookCatalog c, PricingResult pricing, PriceInfoVO priceInfo) {
        String title = "高价书提醒 · 《" + abbreviate(c.getTitle(), 40) + "》 ISBN " + c.getIsbn13();
        StringBuilder detail = new StringBuilder("扫码判定为高价书，建议转人工定价。");
        if (priceInfo != null) {
            if (priceInfo.getOnSaleCount() != null) {
                detail.append("在售 ").append(priceInfo.getOnSaleCount()).append(" 本；");
            }
            if (priceInfo.getMedianPrice() != null) {
                detail.append("中位价 ¥").append(priceInfo.getMedianPrice()).append("；");
            }
        }
        if (pricing.getRefPrice() != null) {
            detail.append("参考价 ¥").append(pricing.getRefPrice()).append("；");
        }
        if (c.getOrigPrice() != null) {
            detail.append("原价 ¥").append(c.getOrigPrice()).append("。");
        }
        messageService.publishDeduped("WARN", title, detail.toString(), 24);
    }

    private static String abbreviate(String s, int max) {
        if (s == null) {
            return "";
        }
        return s.length() > max ? s.substring(0, max) + "…" : s;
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
