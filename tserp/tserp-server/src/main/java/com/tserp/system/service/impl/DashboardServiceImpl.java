package com.tserp.system.service.impl;

import com.tserp.api.enums.BookItemStatus;
import com.tserp.api.enums.OrderStatus;
import com.tserp.oms.service.OrderService;
import com.tserp.system.service.DashboardService;
import com.tserp.system.vo.DashboardStatsVO;
import com.tserp.wms.service.BookItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class DashboardServiceImpl implements DashboardService {

    private final BookItemService bookItemService;
    private final OrderService orderService;

    @Override
    public DashboardStatsVO stats() {
        return DashboardStatsVO.builder()
                .todayInbound(bookItemService.countInboundToday())
                .pendingListing(bookItemService.countByStatus(BookItemStatus.INBOUND))
                .pendingShip(orderService.countByStatus(OrderStatus.WAIT_SHIP))
                .abnormalOrder(orderService.countByStatus(OrderStatus.REFUNDING))
                .build();
    }
}
