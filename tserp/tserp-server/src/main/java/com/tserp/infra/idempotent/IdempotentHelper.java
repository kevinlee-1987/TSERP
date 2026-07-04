package com.tserp.infra.idempotent;

import cn.hutool.json.JSONUtil;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.function.Supplier;

/**
 * PDA 写接口幂等（编码规范4）：Redis SETNX 去重 TTL 24h。
 * 首次执行占锁→执行业务→回填响应 JSON；重放直接返回缓存响应（离线队列重放拿到同样结果）；
 * 并发同 requestId（双击/网络重试）在业务执行中时报重复请求。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class IdempotentHelper {

    private static final String KEY_PREFIX = "tserp:idem:";
    private static final String LOCK_PLACEHOLDER = "__EXECUTING__";
    private static final Duration TTL = Duration.ofHours(24);

    private final StringRedisTemplate redis;

    public <T> T execute(String requestId, Class<T> resultType, Supplier<T> action) {
        String key = KEY_PREFIX + requestId;

        Boolean first = redis.opsForValue().setIfAbsent(key, LOCK_PLACEHOLDER, TTL);
        if (Boolean.FALSE.equals(first)) {
            String cached = redis.opsForValue().get(key);
            if (cached == null || LOCK_PLACEHOLDER.equals(cached)) {
                // 同 requestId 正在执行（并发双击）
                throw new BizException(ErrorCode.DUPLICATE_REQUEST);
            }
            log.info("幂等重放 requestId={}, 返回缓存结果", requestId);
            return JSONUtil.toBean(cached, resultType);
        }

        try {
            T result = action.get();
            redis.opsForValue().set(key, JSONUtil.toJsonStr(result), TTL);
            return result;
        } catch (Exception e) {
            // 业务失败释放锁，允许客户端重试
            redis.delete(key);
            throw e;
        }
    }
}
