package com.tserp.oms.service;

import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.alert.AlertService;
import com.tserp.oms.entity.ShipmentCallback;
import com.tserp.oms.mapper.ShipmentCallbackMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发货回传补传：pushShipment 失败落队列，定时/人工重试至成功。
 * PENDING=待自动重试；SUCCESS=已回传；FAILED=自动重试耗尽转人工（仅人工可再试）。
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ShipmentCallbackService {

    /** 自动重试上限；耗尽转 FAILED 并告警 */
    private static final int MAX_ATTEMPTS = 5;
    private static final int DUE_BATCH = 50;

    private final ShipmentCallbackMapper mapper;
    private final ChannelGateway channelGateway;
    private final AlertService alertService;

    /** 发货时回传失败 → 入队待补传（按订单 upsert，attempts=1，5 分钟后首次重试）。 */
    public void recordFailure(Long orderId, String channel, String channelOrderNo,
                              String carrier, String trackingNo, String error) {
        ShipmentCallback c = new ShipmentCallback();
        c.setOrderId(orderId);
        c.setChannel(channel);
        c.setChannelOrderNo(channelOrderNo);
        c.setCarrier(carrier);
        c.setTrackingNo(trackingNo);
        c.setStatus("PENDING");
        c.setAttempts(1);
        c.setLastError(truncate(error));
        c.setNextRetryAt(LocalDateTime.now().plusMinutes(5));
        mapper.upsert(c);
        alertService.alert("发货回传失败待补传",
                String.format("订单 %s/%s 发货回传失败已入补传队列: %s", channel, channelOrderNo, truncate(error)));
    }

    /** 定时批量自动重试到期任务，返回本次成功补传数。 */
    public int retryDue() {
        List<ShipmentCallback> due = mapper.findDue(LocalDateTime.now(), DUE_BATCH);
        int ok = 0;
        for (ShipmentCallback c : due) {
            if (attempt(c)) {
                ok++;
            }
        }
        return ok;
    }

    /** 补传队列分页（可按状态过滤）。 */
    public com.tserp.api.dto.PageVO<ShipmentCallback> page(long current, long size, String status) {
        com.baomidou.mybatisplus.extension.plugins.pagination.Page<ShipmentCallback> p =
                new com.baomidou.mybatisplus.extension.plugins.pagination.Page<>(current, size);
        com.baomidou.mybatisplus.core.metadata.IPage<ShipmentCallback> r = mapper.selectPage(p,
                com.baomidou.mybatisplus.core.toolkit.Wrappers.<ShipmentCallback>lambdaQuery()
                        .eq(status != null && !status.isBlank(), ShipmentCallback::getStatus, status)
                        .orderByDesc(ShipmentCallback::getUpdatedAt));
        return new com.tserp.api.dto.PageVO<>(r.getRecords(), r.getTotal(), r.getCurrent(), r.getSize());
    }

    /** 人工补传单条（可重试已 FAILED 的）。 */
    public void retryOne(Long id) {
        ShipmentCallback c = mapper.selectById(id);
        if (c == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "补传任务不存在: " + id);
        }
        if ("SUCCESS".equals(c.getStatus())) {
            return;
        }
        // 人工重试重置为待重试再尝试，失败仍按次数累加
        c.setStatus("PENDING");
        attempt(c);
    }

    /** 尝试一次回传：成功→SUCCESS；失败→累加次数，超限转 FAILED 告警，否则退避后再排队。 */
    private boolean attempt(ShipmentCallback c) {
        try {
            channelGateway.logistics(c.getChannel())
                    .pushShipment(c.getChannelOrderNo(), c.getCarrier(), c.getTrackingNo());
            c.setStatus("SUCCESS");
            c.setLastError(null);
            c.setNextRetryAt(null);
            mapper.updateById(c);
            log.info("发货补传成功 order={} {}/{}", c.getOrderId(), c.getChannel(), c.getChannelOrderNo());
            return true;
        } catch (Exception e) {
            int attempts = (c.getAttempts() == null ? 0 : c.getAttempts()) + 1;
            c.setAttempts(attempts);
            c.setLastError(truncate(e.getMessage()));
            if (attempts >= MAX_ATTEMPTS) {
                c.setStatus("FAILED");
                c.setNextRetryAt(null);
                alertService.alert("发货补传多次失败转人工",
                        String.format("订单 %s/%s 补传 %d 次仍失败: %s",
                                c.getChannel(), c.getChannelOrderNo(), attempts, truncate(e.getMessage())));
            } else {
                c.setStatus("PENDING");
                // 指数退避：5→10→20→40 分钟
                c.setNextRetryAt(LocalDateTime.now().plusMinutes(5L * (1L << (attempts - 1))));
            }
            mapper.updateById(c);
            log.warn("发货补传失败 order={} 第{}次: {}", c.getOrderId(), attempts, e.getMessage());
            return false;
        }
    }

    private static String truncate(String s) {
        if (s == null) {
            return null;
        }
        return s.length() > 500 ? s.substring(0, 500) : s;
    }
}
