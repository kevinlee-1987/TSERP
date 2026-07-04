package com.tserp.product.sync;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.HashMap;
import java.util.Map;

/**
 * STOCK_SYNC_EVENT 生产端：写 Redis Stream，消费端异步同步各渠道。
 *
 * 两条并发安全铁律（并发压测教训）：
 * 1. 事件不携带 avail —— 发布时的库存快照会因事务隔离脏读/事件乱序而错误，
 *    可售数由消费端处理时重算（单一事实源，后到事件天然收敛到最新状态）；
 * 2. 事务内发布延迟到提交后 —— 否则消费端可能在锁定未提交时读到旧库存。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class StockSyncPublisher {

    public static final String STREAM_KEY = "tserp:stream:stock-sync";

    private final StringRedisTemplate redis;

    public void publishAggrSync(String isbn13, String grade) {
        Map<String, String> fields = new HashMap<>();
        fields.put("type", StockSyncEvent.Type.AGGR_SYNC.name());
        fields.put("isbn13", isbn13);
        fields.put("grade", grade);
        publishAfterCommit(fields);
    }

    public void publishSingleSold(Long soldListingId) {
        Map<String, String> fields = new HashMap<>();
        fields.put("type", StockSyncEvent.Type.SINGLE_SOLD.name());
        fields.put("soldListingId", soldListingId.toString());
        publishAfterCommit(fields);
    }

    private void publishAfterCommit(Map<String, String> fields) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override
                public void afterCommit() {
                    doPublish(fields);
                }
            });
        } else {
            doPublish(fields);
        }
    }

    private void doPublish(Map<String, String> fields) {
        redis.opsForStream().add(STREAM_KEY, fields);
        log.info("STOCK_SYNC_EVENT 已发布: {}", fields);
    }
}
