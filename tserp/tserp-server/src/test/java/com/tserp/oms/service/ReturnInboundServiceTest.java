package com.tserp.oms.service;

import com.tserp.api.enums.StockAction;
import com.tserp.common.exception.BizException;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockLogService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 退货入库联动一书一码：SOLD→RETURN_CHECK 收货、RETURN_CHECK→INBOUND/SCRAP 质检 + 流水。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ReturnInboundServiceTest {

    @Mock
    private OrderItemMapper orderItemMapper;
    @Mock
    private BookItemService bookItemService;
    @Mock
    private StockLogService stockLogService;
    @InjectMocks
    private ReturnInboundService service;

    private void oneItem() {
        OrderItem it = new OrderItem();
        it.setOrderId(1L);
        it.setBookItemId(11L);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(it));
        BookItem book = new BookItem();
        book.setId(11L);
        book.setItemCode("TS-11");
        when(bookItemService.findById(11L)).thenReturn(Optional.of(book));
    }

    @Test
    @DisplayName("receiveReturn: 册 SOLD→RETURN_CHECK + RETURN 流水，返回收货册数")
    void receiveReturn() {
        oneItem();
        when(bookItemService.receiveReturn(11L)).thenReturn(true);

        int n = service.receiveReturn(1L, "ASO:7");

        assertEquals(1, n);
        verify(bookItemService).receiveReturn(11L);
        verify(stockLogService).record(eq("TS-11"), eq(StockAction.RETURN), any(), any(), any(), eq("ASO:7"));
    }

    @Test
    @DisplayName("receiveReturn: 缺册宽容跳过，不写流水")
    void receiveReturnSkipsMissing() {
        OrderItem it = new OrderItem();
        it.setOrderId(1L);
        it.setBookItemId(99L);
        when(orderItemMapper.selectList(any())).thenReturn(List.of(it));
        when(bookItemService.findById(99L)).thenReturn(Optional.empty());

        int n = service.receiveReturn(1L, "ASO:7");

        assertEquals(0, n);
        verify(stockLogService, never()).record(any(), any(), any(), any(), any(), any());
    }

    @Test
    @DisplayName("recheck resale: RETURN_CHECK→INBOUND(可降档)")
    void recheckResale() {
        oneItem();
        when(bookItemService.recheckResale(11L, "P7")).thenReturn(true);

        service.recheck(1L, true, "P7", 9L, "ASO:7");

        verify(bookItemService).recheckResale(11L, "P7");
        verify(stockLogService, never()).record(any(), eq(StockAction.LOSS), any(), any(), any(), any());
    }

    @Test
    @DisplayName("recheck scrap: 报废 + LOSS 流水")
    void recheckScrap() {
        oneItem();
        when(bookItemService.recheckScrap(11L)).thenReturn(true);

        service.recheck(1L, false, null, 9L, "ASO:7");

        verify(bookItemService).recheckScrap(11L);
        verify(stockLogService).record(eq("TS-11"), eq(StockAction.LOSS), any(), any(), eq(9L), eq("ASO:7"));
    }

    @Test
    @DisplayName("recheck: 非法品相码 → 报错")
    void recheckIllegalGrade() {
        assertThrows(BizException.class, () -> service.recheck(1L, true, "NOPE", 9L, "ASO:7"));
    }

    @Test
    @DisplayName("recheck: 册状态不符 → 报错终止")
    void recheckWrongState() {
        oneItem();
        when(bookItemService.recheckResale(11L, "P7")).thenReturn(false);
        assertThrows(BizException.class, () -> service.recheck(1L, true, "P7", 9L, "ASO:7"));
    }
}
