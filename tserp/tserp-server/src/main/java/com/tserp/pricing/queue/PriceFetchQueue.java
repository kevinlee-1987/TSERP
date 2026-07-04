package com.tserp.pricing.queue;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

/**
 * 价格抓取队列（Redis List×2 优先级 + Set 去重）。
 * 高优先级：扫码未命中（人在等）；低优先级：夜间批量预抓。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PriceFetchQueue {

    public static final String KEY_HIGH = "tserp:price:fetch:high";
    public static final String KEY_LOW = "tserp:price:fetch:low";
    /** 入队去重集合：已在队列中的 ISBN 不重复入队 */
    public static final String KEY_QUEUED = "tserp:price:fetch:queued";

    private final StringRedisTemplate redis;

    public void enqueueHigh(String isbn13) {
        enqueue(KEY_HIGH, isbn13);
    }

    public void enqueueLow(String isbn13) {
        enqueue(KEY_LOW, isbn13);
    }

    private void enqueue(String queueKey, String isbn13) {
        Long added = redis.opsForSet().add(KEY_QUEUED, isbn13);
        if (added != null && added > 0) {
            redis.opsForList().rightPush(queueKey, isbn13);
        }
    }

    /** 出队：高优先级优先，空返回 null；出队即从去重集合移除 */
    public String poll() {
        String isbn = redis.opsForList().leftPop(KEY_HIGH);
        if (isbn == null) {
            isbn = redis.opsForList().leftPop(KEY_LOW);
        }
        if (isbn != null) {
            redis.opsForSet().remove(KEY_QUEUED, isbn);
        }
        return isbn;
    }

    public long pendingCount() {
        Long high = redis.opsForList().size(KEY_HIGH);
        Long low = redis.opsForList().size(KEY_LOW);
        return (high == null ? 0 : high) + (low == null ? 0 : low);
    }
}
