package com.tserp.oms.job;

import com.tserp.api.enums.Channel;
import com.tserp.channel.adapter.ChannelAfterSaleDTO;
import com.tserp.channel.adapter.ChannelOrderDTO;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.oms.service.AfterSaleOrderService;
import com.tserp.oms.service.OrderService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 订单轮询 Job（03 文档 3.3：轮询 + 推送双通道归集）
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class OrderPullJob {

    private final ChannelGateway channelGateway;
    private final OrderService orderService;
    private final AfterSaleOrderService afterSaleOrderService;

    private LocalDateTime lastPullAt = LocalDateTime.now().minusHours(1);
    private LocalDateTime lastAfterSalePullAt = LocalDateTime.now().minusHours(1);

    @Scheduled(fixedDelayString = "${tserp.order.pull-interval-ms:30000}")
    public void pullAllChannels() {
        pullNow();
        pullAfterSalesNow();
    }

    /** 手动触发入口（Admin 接口/验收用） */
    public int pullNow() {
        LocalDateTime since = lastPullAt;
        lastPullAt = LocalDateTime.now();
        int total = 0;
        for (Channel channel : Channel.values()) {
            // 不支持订单能力的渠道（如仅商品的平台）优雅跳过，不必 try/catch
            if (!channelGateway.supports(channel.name(), Capability.ORDER)) {
                continue;
            }
            try {
                List<ChannelOrderDTO> orders = channelGateway.order(channel.name()).pullOrders(since);
                for (ChannelOrderDTO dto : orders) {
                    try {
                        orderService.ingest(channel.name(), dto);
                        total++;
                    } catch (Exception e) {
                        log.error("订单入库失败 {}/{}: {}", channel, dto.getChannelOrderNo(), e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("渠道 {} 拉单失败: {}", channel, e.getMessage());
            }
        }
        return total;
    }

    /** 售后拉取兜底（回调优先，拉取补偿）：AFTER_SALE 能力渠道 → canonical after_sale_order 幂等入库。 */
    public int pullAfterSalesNow() {
        LocalDateTime since = lastAfterSalePullAt;
        lastAfterSalePullAt = LocalDateTime.now();
        int total = 0;
        for (Channel channel : Channel.values()) {
            if (!channelGateway.supports(channel.name(), Capability.AFTER_SALE)) {
                continue;
            }
            try {
                List<ChannelAfterSaleDTO> list = channelGateway.afterSale(channel.name()).pullAfterSales(since);
                for (ChannelAfterSaleDTO dto : list) {
                    try {
                        afterSaleOrderService.ingest(channel.name(), dto);
                        total++;
                    } catch (Exception e) {
                        log.error("售后入库失败 {}/{}: {}", channel, dto.getChannelAfterSaleNo(), e.getMessage());
                    }
                }
            } catch (Exception e) {
                log.warn("渠道 {} 拉售后失败: {}", channel, e.getMessage());
            }
        }
        return total;
    }
}
