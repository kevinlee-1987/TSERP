package com.tserp.infra.idempotent;

import com.tserp.api.dto.inbound.InboundVO;
import com.tserp.common.exception.BizException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.Duration;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T2.2 AC：requestId 重放不产生新记录（返回缓存结果，业务只执行一次）
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class IdempotentHelperTest {

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOps;

    private IdempotentHelper helper;

    private final AtomicInteger executions = new AtomicInteger();

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOps);
        helper = new IdempotentHelper(redis);
        executions.set(0);
    }

    private InboundVO action() {
        executions.incrementAndGet();
        return InboundVO.builder().itemCode("TS260704000001").refPrice(new BigDecimal("20.00")).build();
    }

    @Test
    @DisplayName("首次执行: 占锁 → 执行业务 → 回填响应")
    void firstExecution() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

        InboundVO vo = helper.execute("req-1", InboundVO.class, this::action);

        assertEquals("TS260704000001", vo.getItemCode());
        assertEquals(1, executions.get());
        verify(valueOps).set(eq("tserp:idem:req-1"), anyString(), any(Duration.class));
    }

    @Test
    @DisplayName("重放: 不执行业务, 返回缓存的相同结果")
    void replayReturnsCache() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);
        when(valueOps.get("tserp:idem:req-1"))
                .thenReturn("{\"itemCode\":\"TS260704000001\",\"refPrice\":20.00}");

        InboundVO vo = helper.execute("req-1", InboundVO.class, this::action);

        assertEquals("TS260704000001", vo.getItemCode());
        assertEquals(0, executions.get());
    }

    @Test
    @DisplayName("并发同 requestId(执行中) → 报重复请求")
    void concurrentDuplicateRejected() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(false);
        when(valueOps.get(anyString())).thenReturn("__EXECUTING__");

        assertThrows(BizException.class, () -> helper.execute("req-1", InboundVO.class, this::action));
        assertEquals(0, executions.get());
    }

    @Test
    @DisplayName("业务失败: 释放锁允许重试")
    void failureReleasesLock() {
        when(valueOps.setIfAbsent(anyString(), anyString(), any(Duration.class))).thenReturn(true);

        assertThrows(RuntimeException.class, () -> helper.execute("req-1", InboundVO.class, () -> {
            throw new RuntimeException("db down");
        }));
        verify(redis).delete("tserp:idem:req-1");
    }

    private static String eq(String value) {
        return org.mockito.ArgumentMatchers.eq(value);
    }
}
