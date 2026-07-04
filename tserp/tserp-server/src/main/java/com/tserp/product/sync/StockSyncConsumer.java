package com.tserp.product.sync;

import com.tserp.product.service.ListingService;
import com.tserp.wms.service.StockQueryService;
import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;

/**
 * STOCK_SYNC_EVENT 消费端（消费组模式，多实例安全）。
 * 渠道级重试与终态告警在 ListingService 内完成，事件本身处理完即 ACK。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockSyncConsumer {

    private static final String GROUP = "tserp-stock-sync";
    private static final String CONSUMER = "server-1";

    private final StringRedisTemplate redis;
    private final ListingService listingService;
    private final StockQueryService stockQueryService;

    @PostConstruct
    public void initGroup() {
        try {
            redis.opsForStream().createGroup(StockSyncPublisher.STREAM_KEY, ReadOffset.from("0"), GROUP);
        } catch (Exception e) {
            // 组已存在
        }
    }

    @Scheduled(fixedDelayString = "${tserp.stock-sync.consume-interval-ms:300}")
    public void consume() {
        List<MapRecord<String, Object, Object>> records = redis.opsForStream().read(
                Consumer.from(GROUP, CONSUMER),
                StreamReadOptions.empty().count(10),
                StreamOffset.create(StockSyncPublisher.STREAM_KEY, ReadOffset.lastConsumed()));
        if (records == null || records.isEmpty()) {
            return;
        }
        for (MapRecord<String, Object, Object> record : records) {
            try {
                handle(record.getValue());
            } catch (Exception e) {
                log.error("STOCK_SYNC_EVENT 处理异常 {}: {}", record.getValue(), e.getMessage());
            } finally {
                // 渠道级失败已在 ListingService 内落 FAILED+告警，事件不再重放
                redis.opsForStream().acknowledge(StockSyncPublisher.STREAM_KEY, GROUP, record.getId());
            }
        }
    }

    private void handle(Map<Object, Object> fields) {
        String type = String.valueOf(fields.get("type"));
        if (StockSyncEvent.Type.SINGLE_SOLD.name().equals(type)) {
            listingService.onSingleSold(Long.valueOf(String.valueOf(fields.get("soldListingId"))));
        } else {
            String isbn13 = String.valueOf(fields.get("isbn13"));
            String grade = String.valueOf(fields.get("grade"));
            // 可售数在消费时重算（不信事件快照）：并发出单/乱序事件都收敛到 DB 最新状态
            int avail = stockQueryService.countInStockByGrade(isbn13).getOrDefault(grade, 0);
            listingService.syncChannels(isbn13, grade, avail);
        }
    }
}
