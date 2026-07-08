package com.tserp.oms.job;

import com.tserp.oms.service.ShipmentCallbackService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 发货回传补传定时 Job：周期性重试 PENDING 到期任务，指数退避，超限转 FAILED 告警。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ShipmentCallbackJob {

    private final ShipmentCallbackService shipmentCallbackService;

    @Scheduled(fixedDelayString = "${tserp.shipment.retry-interval-ms:60000}")
    public void retry() {
        int ok = shipmentCallbackService.retryDue();
        if (ok > 0) {
            log.info("发货补传定时: 成功 {} 单", ok);
        }
    }
}
