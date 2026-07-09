package com.tserp.oms.service;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.oms.entity.LogisticsOrder;
import com.tserp.oms.mapper.LogisticsOrderMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * 物流单（canonical）服务：发货回传时按 order_id 幂等 upsert；轨迹推进留 T6.3。
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogisticsOrderService {

    private final LogisticsOrderMapper mapper;

    /** 发货回传：创建/更新物流单为 SHIPPED（幂等，补传重入不重复建单）。 */
    public void onShipped(Long orderId, String channel, String carrier, String trackingNo) {
        LogisticsOrder o = new LogisticsOrder();
        o.setOrderId(orderId);
        o.setChannel(channel);
        o.setCarrier(carrier);
        o.setTrackingNo(trackingNo);
        o.setStatus("SHIPPED");
        o.setPushedAt(LocalDateTime.now());
        mapper.upsert(o);
    }

    public PageVO<LogisticsOrder> page(long current, long size, String status) {
        IPage<LogisticsOrder> p = mapper.selectPage(new Page<>(current, size),
                Wrappers.<LogisticsOrder>lambdaQuery()
                        .eq(status != null && !status.isBlank(), LogisticsOrder::getStatus, status)
                        .orderByDesc(LogisticsOrder::getId));
        return new PageVO<>(p.getRecords(), p.getTotal(), p.getCurrent(), p.getSize());
    }
}
