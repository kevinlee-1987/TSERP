package com.tserp.inbound.service;

import com.tserp.api.dto.inbound.BindLocationRequest;
import com.tserp.api.dto.inbound.InboundRequest;
import com.tserp.api.dto.inbound.InboundVO;
import com.tserp.api.enums.ScanSuggestion;
import com.tserp.api.enums.StockAction;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.exception.BizException;
import com.tserp.finance.service.PurchaseService;
import com.tserp.inbound.service.impl.InboundServiceImpl;
import com.tserp.infra.idempotent.IdempotentHelper;
import com.tserp.pricing.engine.PricingEngine;
import com.tserp.pricing.engine.PricingResult;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.entity.Location;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.LocationService;
import com.tserp.wms.service.StockLogService;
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
import java.util.Optional;
import java.util.function.Supplier;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 入库链路：决策分支 / stock_log 埋点 / 批次计数 / 绑位校验
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class InboundServiceTest {

    @Mock
    private IdempotentHelper idempotentHelper;

    @Mock
    private ItemCodeGenerator codeGenerator;

    @Mock
    private BookCatalogService catalogService;

    @Mock
    private PriceService priceService;

    @Mock
    private PricingEngine pricingEngine;

    @Mock
    private BookItemService bookItemService;

    @Mock
    private LocationService locationService;

    @Mock
    private StockLogService stockLogService;

    @Mock
    private PurchaseService purchaseService;

    @Mock
    private com.tserp.inbound.service.RejectLogService rejectLogService;

    @InjectMocks
    private InboundServiceImpl inboundService;

    @BeforeEach
    @SuppressWarnings("unchecked")
    void setUp() {
        // 幂等层直通，专注业务逻辑（幂等本身见 IdempotentHelperTest）
        when(idempotentHelper.execute(anyString(), any(), any()))
                .thenAnswer(inv -> ((Supplier<Object>) inv.getArgument(2)).get());
        when(pricingEngine.evaluate(any(), any(), any(), any(), any())).thenReturn(
                PricingResult.builder().refPrice(new BigDecimal("17.00"))
                        .buyPrice(new BigDecimal("5.10")).suggestion(ScanSuggestion.BUY).build());
        when(codeGenerator.next()).thenReturn("TS260704000099");
    }

    private InboundRequest req(String decision) {
        InboundRequest r = new InboundRequest();
        r.setRequestId("req-1");
        r.setIsbn13("9787020002207");
        r.setConditionGrade("P8");
        r.setDefectTags(List.of("笔记"));
        r.setBatchId(5L);
        r.setDecision(decision);
        return r;
    }

    @Test
    @DisplayName("IN: 建实例 + stock_log(INBOUND) + 批次+1 + CPCL指令")
    void inboundIn() {
        InboundVO vo = inboundService.inbound(req("IN"), 9L);

        assertEquals("TS260704000099", vo.getItemCode());
        assertNotNull(vo.getPrintPayload());
        assertTrue(vo.getPrintPayload().contains("BARCODE 128"));
        assertTrue(vo.getPrintPayload().contains("TS260704000099"));
        assertEquals(new BigDecimal("17.00"), vo.getRefPrice());

        ArgumentCaptor<BookItem> captor = ArgumentCaptor.forClass(BookItem.class);
        verify(bookItemService).create(captor.capture());
        assertEquals("INBOUND", captor.getValue().getStatus());
        assertEquals("P8", captor.getValue().getConditionGrade());
        assertEquals(9L, captor.getValue().getSorterId());

        verify(stockLogService).record(eq("TS260704000099"), eq(StockAction.INBOUND),
                any(), any(), eq(9L), eq("BATCH:5"));
        verify(purchaseService).increaseActualQty(5L);
    }

    @Test
    @DisplayName("REJECT/SCRAP: 不建实例不发码, 但入打回/报废台账(幂等)")
    void inboundRejectScrap() {
        InboundVO vo = inboundService.inbound(req("REJECT"), 9L);

        assertNull(vo.getItemCode());
        verify(bookItemService, never()).create(any());
        verify(codeGenerator, never()).next();
        verify(purchaseService, never()).increaseActualQty(anyLong());

        ArgumentCaptor<com.tserp.inbound.entity.RejectLog> captor =
                ArgumentCaptor.forClass(com.tserp.inbound.entity.RejectLog.class);
        verify(rejectLogService).record(captor.capture());
        com.tserp.inbound.entity.RejectLog rl = captor.getValue();
        assertEquals("REJECT", rl.getDecision());
        assertEquals("9787020002207", rl.getIsbn13());
        assertEquals("P8", rl.getGrade());
        assertEquals(5L, rl.getBatchId());
        assertEquals(9L, rl.getOperatorId());
    }

    @Test
    @DisplayName("离线盲收: 使用 PDA 预取号段条码, 服务端不发号")
    void inboundWithPresetCode() {
        InboundRequest r = req("IN");
        r.setPresetItemCode("TS260704000500");

        InboundVO vo = inboundService.inbound(r, 9L);

        assertEquals("TS260704000500", vo.getItemCode());
        verify(codeGenerator, never()).next();
    }

    @Test
    @DisplayName("绑位: 成功走 MOVE 埋点; 图书码/库位码不存在报错")
    void bindLocation() {
        BookItem item = new BookItem();
        item.setId(1L);
        item.setItemCode("TS260704000099");
        Location loc = new Location();
        loc.setId(3L);
        loc.setCode("A01-01-01");
        when(bookItemService.findByCode("TS260704000099")).thenReturn(Optional.of(item));
        when(locationService.findByCode("A01-01-01")).thenReturn(Optional.of(loc));

        BindLocationRequest r = new BindLocationRequest();
        r.setRequestId("req-2");
        r.setItemCode("TS260704000099");
        r.setLocationCode("A01-01-01");
        inboundService.bindLocation(r, 9L);

        verify(bookItemService).bindLocation(1L, 3L);
        verify(stockLogService).record(eq("TS260704000099"), eq(StockAction.MOVE),
                any(), eq(3L), eq(9L), any());

        // 库位不存在
        when(locationService.findByCode("A01-01-01")).thenReturn(Optional.empty());
        assertThrows(BizException.class, () -> inboundService.bindLocation(r, 9L));
    }

    @Test
    @DisplayName("非法品相码 → 参数错误")
    void invalidGrade() {
        InboundRequest r = req("IN");
        r.setConditionGrade("P99");
        assertThrows(BizException.class, () -> inboundService.inbound(r, 9L));
    }
}
