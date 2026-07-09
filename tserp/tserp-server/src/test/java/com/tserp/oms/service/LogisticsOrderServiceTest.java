package com.tserp.oms.service;

import com.tserp.oms.entity.LogisticsOrder;
import com.tserp.oms.mapper.LogisticsOrderMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.Mockito.verify;

/**
 * 物流单 canonical 服务：发货即建/更新为 SHIPPED（按 order_id 幂等 upsert）。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
class LogisticsOrderServiceTest {

    @Mock
    private LogisticsOrderMapper mapper;
    @InjectMocks
    private LogisticsOrderService service;

    @Test
    @DisplayName("onShipped: 落 SHIPPED + 承运商/单号/时间，走 upsert 幂等")
    void onShippedUpserts() {
        service.onShipped(100L, "PDD", "SF", "SF123456789");

        ArgumentCaptor<LogisticsOrder> cap = ArgumentCaptor.forClass(LogisticsOrder.class);
        verify(mapper).upsert(cap.capture());
        LogisticsOrder o = cap.getValue();
        assertEquals(100L, o.getOrderId());
        assertEquals("PDD", o.getChannel());
        assertEquals("SF", o.getCarrier());
        assertEquals("SF123456789", o.getTrackingNo());
        assertEquals("SHIPPED", o.getStatus());
        assertNotNull(o.getPushedAt());
    }
}
