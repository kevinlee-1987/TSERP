package com.tserp.pricing.job;

import com.tserp.pricing.provider.PriceInfo;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.service.StockQueryService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T1.2 AC: Job 手动触发可批量刷新
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
class PriceRefreshJobTest {

    @Mock
    private PriceFetchQueue fetchQueue;

    @Mock
    private PriceService priceService;

    @Mock
    private StockQueryService stockQueryService;

    @InjectMocks
    private PriceRefreshJob job;

    @Test
    @DisplayName("手动触发: 在库 ISBN 去重批量入低优先级队列")
    void triggerEnqueuesAllInStockIsbn() {
        when(stockQueryService.listInStockIsbn())
                .thenReturn(List.of("9787020002207", "9787536692930"));

        int count = job.trigger();

        assertEquals(2, count);
        verify(fetchQueue).enqueueLow("9787020002207");
        verify(fetchQueue).enqueueLow("9787536692930");
    }

    @Test
    @DisplayName("消费者: 队列有值时调 refresh, 空队列不动作")
    void consumeQueue() {
        when(fetchQueue.poll()).thenReturn("9787020002207");
        when(priceService.refresh("9787020002207"))
                .thenReturn(Optional.of(PriceInfo.builder().isbn13("9787020002207").build()));

        job.consumeQueue();
        verify(priceService).refresh("9787020002207");

        when(fetchQueue.poll()).thenReturn(null);
        job.consumeQueue();
        verify(priceService, never()).refresh(org.mockito.ArgumentMatchers.argThat(s -> !"9787020002207".equals(s)));
    }
}
