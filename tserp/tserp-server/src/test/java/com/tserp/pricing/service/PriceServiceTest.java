package com.tserp.pricing.service;

import cn.hutool.json.JSONUtil;
import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.pricing.entity.PriceSnapshot;
import com.tserp.pricing.mapper.PriceSnapshotMapper;
import com.tserp.pricing.provider.PriceInfo;
import com.tserp.pricing.provider.PriceSourceProvider;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.impl.PriceServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T1.2 AC：读路径未命中入队立即返回 / 快照>30天 stale=true / 缓存与刷新
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class PriceServiceTest {

    private static final String ISBN = "9787020002207";

    @Mock
    private PriceSnapshotMapper snapshotMapper;

    @Mock
    private PriceFetchQueue fetchQueue;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOps;

    @Mock
    private PriceSourceProvider provider;

    private PriceServiceImpl priceService;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(provider.priority()).thenReturn(1);
        priceService = new PriceServiceImpl(snapshotMapper, fetchQueue, redis, List.of(provider), 7, 30);
    }

    @Test
    @DisplayName("AC1: 缓存与快照全未命中 → 立即返回 empty 且 ISBN 入高优先级队列")
    void missReturnsEmptyAndEnqueues() {
        when(valueOps.get(anyString())).thenReturn(null);
        when(snapshotMapper.selectOne(any())).thenReturn(null);

        Optional<PriceInfoVO> result = priceService.getPriceInfo(ISBN);

        assertTrue(result.isEmpty());
        verify(fetchQueue).enqueueHigh(ISBN);
    }

    @Test
    @DisplayName("AC2: 快照超过30天 → 返回 stale=true 并触发低优先级刷新")
    void staleSnapshot() {
        when(valueOps.get(anyString())).thenReturn(null);
        PriceSnapshot old = new PriceSnapshot();
        old.setIsbn13(ISBN);
        old.setMedianPrice(new BigDecimal("20.00"));
        old.setCapturedAt(LocalDateTime.now().minusDays(40));
        when(snapshotMapper.selectOne(any())).thenReturn(old);

        Optional<PriceInfoVO> result = priceService.getPriceInfo(ISBN);

        assertTrue(result.isPresent());
        assertTrue(result.get().getStale());
        verify(fetchQueue).enqueueLow(ISBN);
        verify(fetchQueue, never()).enqueueHigh(any());
    }

    @Test
    @DisplayName("30天内快照 → stale=false 且回写缓存, 不入队")
    void freshSnapshot() {
        when(valueOps.get(anyString())).thenReturn(null);
        PriceSnapshot fresh = new PriceSnapshot();
        fresh.setIsbn13(ISBN);
        fresh.setMedianPrice(new BigDecimal("20.00"));
        fresh.setCapturedAt(LocalDateTime.now().minusDays(3));
        when(snapshotMapper.selectOne(any())).thenReturn(fresh);

        Optional<PriceInfoVO> result = priceService.getPriceInfo(ISBN);

        assertTrue(result.isPresent());
        assertFalse(result.get().getStale());
        verify(valueOps).set(anyString(), anyString(), any(java.time.Duration.class));
        verify(fetchQueue, never()).enqueueLow(any());
        verify(fetchQueue, never()).enqueueHigh(any());
    }

    @Test
    @DisplayName("Redis 缓存命中 → 不查库不入队")
    void redisHit() {
        PriceInfo cached = PriceInfo.builder()
                .isbn13(ISBN).medianPrice(new BigDecimal("18.00"))
                .capturedAt(LocalDateTime.now().minusDays(1)).build();
        when(valueOps.get(anyString())).thenReturn(JSONUtil.toJsonStr(cached));

        Optional<PriceInfoVO> result = priceService.getPriceInfo(ISBN);

        assertTrue(result.isPresent());
        // JSON 往返可能丢 BigDecimal 刻度(18.00→18)，按数值比较
        assertEquals(0, result.get().getMedianPrice().compareTo(new BigDecimal("18.00")));
        verify(snapshotMapper, never()).selectOne(any());
        verify(fetchQueue, never()).enqueueHigh(any());
    }

    @Test
    @DisplayName("refresh 成功 → 落快照 + 写缓存")
    void refreshSavesSnapshotAndCache() {
        when(provider.available()).thenReturn(true);
        when(provider.fetch(ISBN)).thenReturn(Optional.of(PriceInfo.builder()
                .isbn13(ISBN).medianPrice(new BigDecimal("25.00"))
                .minPrice(new BigDecimal("15.00")).maxPrice(new BigDecimal("60.00"))
                .onSaleCount(12).source("mock").capturedAt(LocalDateTime.now()).build()));

        Optional<PriceInfo> result = priceService.refresh(ISBN);

        assertTrue(result.isPresent());
        verify(snapshotMapper).insert(any(PriceSnapshot.class));
        verify(valueOps).set(eq("tserp:price:info:" + ISBN), anyString(), any(java.time.Duration.class));
    }

    @Test
    @DisplayName("refresh: 源不可用(熔断/超额) → 跳过, 全部不可用返回 empty")
    void refreshSkipsUnavailable() {
        when(provider.available()).thenReturn(false);

        assertTrue(priceService.refresh(ISBN).isEmpty());
        verify(provider, never()).fetch(any());
    }

    @Test
    @DisplayName("ingest 奇数条: min/max/中位正确, onSaleCount 空则用条数, 落快照+缓存, source=kongfz")
    void ingestOddComputesDistribution() {
        priceService.ingest(ISBN, List.of(
                new BigDecimal("39.00"), new BigDecimal("230.00"), new BigDecimal("110.00"),
                new BigDecimal("150.00"), new BigDecimal("27.00")), null);

        ArgumentCaptor<PriceSnapshot> captor = ArgumentCaptor.forClass(PriceSnapshot.class);
        verify(snapshotMapper).insert(captor.capture());
        PriceSnapshot s = captor.getValue();
        assertEquals(0, s.getMinPrice().compareTo(new BigDecimal("27.00")));
        assertEquals(0, s.getMaxPrice().compareTo(new BigDecimal("230.00")));
        assertEquals(0, s.getMedianPrice().compareTo(new BigDecimal("110.00")));
        assertEquals(5, s.getOnSaleCount());
        assertEquals("kongfz", s.getSource());
        verify(valueOps).set(eq("tserp:price:info:" + ISBN), anyString(), any(java.time.Duration.class));
    }

    @Test
    @DisplayName("ingest 偶数条: 中位=中间两数均值; onSaleCount 显式传入优先")
    void ingestEvenMedianAndExplicitCount() {
        priceService.ingest(ISBN, List.of(
                new BigDecimal("110.00"), new BigDecimal("27.00"),
                new BigDecimal("150.00"), new BigDecimal("39.00")), 88);

        ArgumentCaptor<PriceSnapshot> captor = ArgumentCaptor.forClass(PriceSnapshot.class);
        verify(snapshotMapper).insert(captor.capture());
        PriceSnapshot s = captor.getValue();
        // 排序 [27,39,110,150] 中位=(39+110)/2=74.50
        assertEquals(0, s.getMedianPrice().compareTo(new BigDecimal("74.50")));
        assertEquals(88, s.getOnSaleCount());
    }

    @Test
    @DisplayName("ingest 空价格 → 不落快照")
    void ingestEmptySkips() {
        priceService.ingest(ISBN, List.of(), null);
        verify(snapshotMapper, never()).insert(any(PriceSnapshot.class));
    }
}
