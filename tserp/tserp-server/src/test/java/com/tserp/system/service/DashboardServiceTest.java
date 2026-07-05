package com.tserp.system.service;

import com.tserp.api.enums.BookItemStatus;
import com.tserp.api.enums.OrderStatus;
import com.tserp.oms.service.OrderService;
import com.tserp.system.service.impl.DashboardServiceImpl;
import com.tserp.system.vo.DashboardStatsVO;
import com.tserp.wms.service.BookItemService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 工作台统计：聚合各模块 Service 计数，校验状态映射正确
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
class DashboardServiceTest {

    @Mock
    private BookItemService bookItemService;

    @Mock
    private OrderService orderService;

    @Test
    @DisplayName("统计: 今日入库/待上架(INBOUND)/待发货(WAIT_SHIP)/异常单(REFUNDING) 映射正确")
    void statsMapsSources() {
        when(bookItemService.countInboundToday()).thenReturn(7L);
        when(bookItemService.countByStatus(BookItemStatus.INBOUND)).thenReturn(12L);
        when(orderService.countByStatus(OrderStatus.WAIT_SHIP)).thenReturn(5L);
        when(orderService.countByStatus(OrderStatus.REFUNDING)).thenReturn(2L);

        DashboardStatsVO stats = new DashboardServiceImpl(bookItemService, orderService).stats();

        assertEquals(7L, stats.getTodayInbound());
        assertEquals(12L, stats.getPendingListing());
        assertEquals(5L, stats.getPendingShip());
        assertEquals(2L, stats.getAbnormalOrder());
        verify(bookItemService).countByStatus(BookItemStatus.INBOUND);
        verify(orderService).countByStatus(OrderStatus.WAIT_SHIP);
        verify(orderService).countByStatus(OrderStatus.REFUNDING);
    }
}
