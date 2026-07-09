package com.tserp.inbound.service.impl;

import cn.hutool.json.JSONUtil;
import com.tserp.api.dto.inbound.BindLocationRequest;
import com.tserp.api.dto.inbound.InboundRequest;
import com.tserp.api.dto.inbound.InboundVO;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.api.enums.ConditionGrade;
import com.tserp.api.enums.StockAction;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.util.IsbnUtil;
import com.tserp.finance.service.PurchaseService;
import com.tserp.inbound.service.CpclBuilder;
import com.tserp.inbound.service.InboundService;
import com.tserp.inbound.entity.RejectLog;
import com.tserp.inbound.service.ItemCodeGenerator;
import com.tserp.infra.idempotent.IdempotentHelper;
import com.tserp.pricing.engine.PricingEngine;
import com.tserp.pricing.engine.PricingResult;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.entity.Location;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.LocationService;
import com.tserp.wms.service.StockLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class InboundServiceImpl implements InboundService {

    private static final int MAX_SEGMENT = 500;

    private final IdempotentHelper idempotentHelper;
    private final ItemCodeGenerator codeGenerator;
    private final BookCatalogService catalogService;
    private final PriceService priceService;
    private final PricingEngine pricingEngine;
    private final BookItemService bookItemService;
    private final LocationService locationService;
    private final StockLogService stockLogService;
    private final PurchaseService purchaseService;
    private final com.tserp.inbound.service.RejectLogService rejectLogService;

    @Override
    public InboundVO inbound(InboundRequest req, Long operatorId) {
        return idempotentHelper.execute(req.getRequestId(), InboundVO.class, () -> doInbound(req, operatorId));
    }

    private InboundVO doInbound(InboundRequest req, Long operatorId) {
        String isbn13 = IsbnUtil.normalize(req.getIsbn13());
        ConditionGrade grade;
        try {
            grade = ConditionGrade.valueOf(req.getConditionGrade());
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_ERROR, "非法品相码: " + req.getConditionGrade());
        }

        if (!"IN".equals(req.getDecision())) {
            // 打回/报废：不产生实例码，仅入台账留痕（request_id 幂等）。
            // TODO(BIZ): 报废称斤计重/打回退供的金额结算维度待业务确认，此处先留决策台账。
            RejectLog rl = new RejectLog();
            rl.setRequestId(req.getRequestId());
            rl.setIsbn13(isbn13);
            rl.setGrade(grade.name());
            rl.setDecision(req.getDecision());
            rl.setDefectTags(req.getDefectTags() == null ? null : JSONUtil.toJsonStr(req.getDefectTags()));
            rl.setBatchId(req.getBatchId());
            rl.setOperatorId(operatorId);
            rejectLogService.record(rl);
            log.info("分拣决策 {} isbn={} operator={} 已入台账", req.getDecision(), isbn13, operatorId);
            return InboundVO.builder().build();
        }

        // 按实选品相计算参考价（用异步缓存价，不阻塞入库）
        Optional<BookCatalog> catalog = catalogService.matchByIsbn(isbn13);
        PricingResult pricing = pricingEngine.evaluate(
                isbn13,
                catalog.map(BookCatalog::getStatus).orElse(null),
                catalog.map(BookCatalog::getOrigPrice).orElse(null),
                grade.name(),
                priceService.getPriceInfo(isbn13).orElse(null));

        // 离线盲收用 PDA 预取号段的条码；在线入库服务端发号
        boolean preset = req.getPresetItemCode() != null && !req.getPresetItemCode().isBlank();
        String itemCode = preset ? req.getPresetItemCode() : codeGenerator.next();

        BookItem item = new BookItem();
        item.setIsbn13(isbn13);
        item.setPurchaseBatchId(req.getBatchId());
        item.setConditionGrade(grade.name());
        item.setDefectTags(req.getDefectTags() == null ? null : JSONUtil.toJsonStr(req.getDefectTags()));
        item.setRefPrice(pricing.getRefPrice());
        item.setStatus(BookItemStatus.INBOUND.name());
        item.setSorterId(operatorId);
        item.setInboundAt(LocalDateTime.now());

        // Redis 计数器丢失/重置可能与存量条码冲突：撞码时换新码重试自愈（预取码除外——重复即报错）
        int attempts = 0;
        while (true) {
            item.setItemCode(itemCode);
            try {
                bookItemService.create(item);
                break;
            } catch (org.springframework.dao.DuplicateKeyException e) {
                if (preset || ++attempts >= 5) {
                    throw new BizException(ErrorCode.PARAM_ERROR, "图书码冲突: " + itemCode);
                }
                log.warn("图书码 {} 已存在(计数器漂移), 换新码重试 {}/5", itemCode, attempts);
                itemCode = codeGenerator.next();
            }
        }

        stockLogService.record(itemCode, StockAction.INBOUND, null, null, operatorId,
                req.getBatchId() == null ? null : "BATCH:" + req.getBatchId());

        if (req.getBatchId() != null) {
            purchaseService.increaseActualQty(req.getBatchId());
        }

        String title = catalog.map(BookCatalog::getTitle).orElse(null);
        return InboundVO.builder()
                .itemCode(itemCode)
                .printPayload(CpclBuilder.bookLabel(itemCode, title, grade.name(), pricing.getRefPrice()))
                .refPrice(pricing.getRefPrice())
                .buyPrice(pricing.getBuyPrice())
                .build();
    }

    @Override
    public void bindLocation(BindLocationRequest req, Long operatorId) {
        idempotentHelper.execute(req.getRequestId(), String.class, () -> {
            BookItem item = bookItemService.findByCode(req.getItemCode())
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书码不存在: " + req.getItemCode()));
            Location location = locationService.findByCode(req.getLocationCode())
                    .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "库位码不存在: " + req.getLocationCode()));

            Long fromLocation = item.getLocationId();
            bookItemService.bindLocation(item.getId(), location.getId());
            stockLogService.record(item.getItemCode(), StockAction.MOVE,
                    fromLocation, location.getId(), operatorId, null);
            return "OK";
        });
    }

    @Override
    public List<String> codeSegment(int count) {
        if (count <= 0 || count > MAX_SEGMENT) {
            throw new BizException(ErrorCode.PARAM_ERROR, "号段数量需在 1-" + MAX_SEGMENT + " 之间");
        }
        return codeGenerator.nextSegment(count);
    }
}
