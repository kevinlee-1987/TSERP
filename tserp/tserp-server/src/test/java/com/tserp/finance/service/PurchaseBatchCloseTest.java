package com.tserp.finance.service;

import com.tserp.common.exception.BizException;
import com.tserp.finance.entity.PurchaseBatch;
import com.tserp.finance.mapper.PurchaseBatchMapper;
import com.tserp.finance.mapper.SupplierMapper;
import com.tserp.finance.service.impl.PurchaseServiceImpl;
import com.tserp.wms.service.StockQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.redis.core.StringRedisTemplate;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T2.1 AC：结批成本分摊，除不尽保留2位、差额记末件，Σcost_allocated == total_cost
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
class PurchaseBatchCloseTest {

    @Mock
    private SupplierMapper supplierMapper;

    @Mock
    private PurchaseBatchMapper batchMapper;

    @Mock
    private StockQueryService stockQueryService;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private com.tserp.system.service.OperationLogService operationLogService;

    @InjectMocks
    private PurchaseServiceImpl purchaseService;

    private PurchaseBatch batch(String totalCost) {
        PurchaseBatch b = new PurchaseBatch();
        b.setId(1L);
        b.setBatchNo("PB20260704001");
        b.setTotalCost(new BigDecimal(totalCost));
        b.setStatus("receiving");
        return b;
    }

    @Test
    @DisplayName("除不尽: 100元/3册 → 前2册33.33, 末件33.34, 合计恰为100")
    void closeWithRemainder() {
        when(batchMapper.selectById(1L)).thenReturn(batch("100.00"));
        when(stockQueryService.listItemIdsByBatch(1L)).thenReturn(List.of(11L, 12L, 13L));

        int allocated = purchaseService.batchClose(1L);
        assertEquals(3, allocated);

        // 前 n-1 册 33.33
        verify(stockQueryService).updateCostAllocated(
                eq(List.of(11L, 12L)), eq(new BigDecimal("33.33")));
        // 末件 100 - 33.33×2 = 33.34
        verify(stockQueryService).updateCostAllocated(
                eq(List.of(13L)), eq(new BigDecimal("33.34")));

        // 33.33×2 + 33.34 == 100.00
        assertEquals(0, new BigDecimal("33.33").multiply(BigDecimal.valueOf(2))
                .add(new BigDecimal("33.34")).compareTo(new BigDecimal("100.00")));

        ArgumentCaptor<PurchaseBatch> captor = ArgumentCaptor.forClass(PurchaseBatch.class);
        verify(batchMapper).updateById(captor.capture());
        assertEquals("closed", captor.getValue().getStatus());
        assertEquals(3, captor.getValue().getActualQty());
        assertEquals(new BigDecimal("33.3333"), captor.getValue().getUnitCost());
    }

    @Test
    @DisplayName("整除: 100元/4册 → 全部25.00, 末件也是25.00")
    void closeExactDivision() {
        when(batchMapper.selectById(1L)).thenReturn(batch("100.00"));
        when(stockQueryService.listItemIdsByBatch(1L)).thenReturn(List.of(1L, 2L, 3L, 4L));

        purchaseService.batchClose(1L);

        verify(stockQueryService).updateCostAllocated(
                eq(List.of(1L, 2L, 3L)), eq(new BigDecimal("25.00")));
        verify(stockQueryService).updateCostAllocated(
                eq(List.of(4L)), eq(new BigDecimal("25.00")));
    }

    @Test
    @DisplayName("极端除不尽: 10元/3册 → 3.33/3.33/3.34")
    void closeSmallAmount() {
        when(batchMapper.selectById(1L)).thenReturn(batch("10.00"));
        when(stockQueryService.listItemIdsByBatch(1L)).thenReturn(List.of(1L, 2L, 3L));

        purchaseService.batchClose(1L);

        verify(stockQueryService).updateCostAllocated(eq(List.of(1L, 2L)), eq(new BigDecimal("3.33")));
        verify(stockQueryService).updateCostAllocated(eq(List.of(3L)), eq(new BigDecimal("3.34")));
    }

    @Test
    @DisplayName("单册批次: 全额记该册")
    void closeSingleItem() {
        when(batchMapper.selectById(1L)).thenReturn(batch("88.88"));
        when(stockQueryService.listItemIdsByBatch(1L)).thenReturn(List.of(9L));

        purchaseService.batchClose(1L);

        verify(stockQueryService).updateCostAllocated(eq(List.of(9L)), eq(new BigDecimal("88.88")));
    }

    @Test
    @DisplayName("空批次结批 → 报错")
    void closeEmptyBatchRejected() {
        when(batchMapper.selectById(1L)).thenReturn(batch("100.00"));
        when(stockQueryService.listItemIdsByBatch(1L)).thenReturn(List.of());

        assertThrows(BizException.class, () -> purchaseService.batchClose(1L));
        verify(batchMapper, never()).updateById(any(PurchaseBatch.class));
    }

    @Test
    @DisplayName("重复结批 → 报错, 不重复分摊")
    void closeTwiceRejected() {
        PurchaseBatch closed = batch("100.00");
        closed.setStatus("closed");
        when(batchMapper.selectById(1L)).thenReturn(closed);

        assertThrows(BizException.class, () -> purchaseService.batchClose(1L));
        verify(stockQueryService, never()).updateCostAllocated(any(Collection.class), any());
    }
}
