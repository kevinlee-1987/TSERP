package com.tserp.pricing.service.impl;

import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.pricing.entity.PriceSnapshot;
import com.tserp.pricing.mapper.PriceSnapshotMapper;
import com.tserp.pricing.provider.PriceInfo;
import com.tserp.pricing.provider.PriceSourceProvider;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * @author tserp
 */
@Slf4j
@Service
public class PriceServiceImpl implements PriceService {

    private static final String CACHE_KEY_PREFIX = "tserp:price:info:";

    private final PriceSnapshotMapper snapshotMapper;
    private final PriceFetchQueue fetchQueue;
    private final StringRedisTemplate redis;
    private final List<PriceSourceProvider> providers;
    private final Duration cacheTtl;
    private final int staleDays;

    public PriceServiceImpl(PriceSnapshotMapper snapshotMapper,
                            PriceFetchQueue fetchQueue,
                            StringRedisTemplate redis,
                            List<PriceSourceProvider> providers,
                            @Value("${tserp.price-source.redis-ttl-days:7}") int cacheTtlDays,
                            @Value("${tserp.price-source.stale-days:30}") int staleDays) {
        this.snapshotMapper = snapshotMapper;
        this.fetchQueue = fetchQueue;
        this.redis = redis;
        // 按优先级排序，刷新时依次尝试
        this.providers = providers.stream()
                .sorted(Comparator.comparingInt(PriceSourceProvider::priority))
                .toList();
        this.cacheTtl = Duration.ofDays(cacheTtlDays);
        this.staleDays = staleDays;
    }

    @Override
    public Optional<PriceInfoVO> getPriceInfo(String isbn13) {
        // L1 Redis
        String cached = redis.opsForValue().get(CACHE_KEY_PREFIX + isbn13);
        if (cached != null) {
            PriceInfo info = JSONUtil.toBean(cached, PriceInfo.class);
            return Optional.of(toVO(info));
        }

        // L2 快照表（取最新一条）
        PriceSnapshot snapshot = snapshotMapper.selectOne(
                Wrappers.<PriceSnapshot>lambdaQuery()
                        .eq(PriceSnapshot::getIsbn13, isbn13)
                        .orderByDesc(PriceSnapshot::getCapturedAt)
                        .last("LIMIT 1"));
        if (snapshot != null) {
            PriceInfo info = fromSnapshot(snapshot);
            cache(info);
            PriceInfoVO vo = toVO(info);
            if (Boolean.TRUE.equals(vo.getStale())) {
                // 过期快照先用着（降级不阻塞），后台低优先级刷新
                fetchQueue.enqueueLow(isbn13);
            }
            return Optional.of(vo);
        }

        // L3 全未命中：入高优先级抓取队列，立即返回空（扫码不等抓取）
        fetchQueue.enqueueHigh(isbn13);
        return Optional.empty();
    }

    @Override
    public Optional<PriceInfo> refresh(String isbn13) {
        for (PriceSourceProvider provider : providers) {
            if (!provider.available()) {
                continue;
            }
            try {
                Optional<PriceInfo> fetched = provider.fetch(isbn13);
                if (fetched.isPresent()) {
                    PriceInfo info = fetched.get();
                    saveSnapshot(info);
                    cache(info);
                    return Optional.of(info);
                }
                // 该源明确未收录 → 不再尝试下一源（避免重复无效调用），直接返回
                return Optional.empty();
            } catch (Exception e) {
                log.warn("价格源 {} 抓取失败 isbn={}: {}", provider.getClass().getSimpleName(), isbn13, e.getMessage());
                // 失败切下一优先级源
            }
        }
        return Optional.empty();
    }

    @Override
    public void ingest(String isbn13, List<BigDecimal> prices, Integer onSaleCount) {
        List<BigDecimal> sorted = prices == null ? List.of()
                : prices.stream().filter(Objects::nonNull).sorted().toList();
        if (sorted.isEmpty()) {
            log.info("爬虫回填空价格 isbn={}, 跳过", isbn13);
            return;
        }
        PriceInfo info = PriceInfo.builder()
                .isbn13(isbn13)
                .minPrice(sorted.get(0))
                .medianPrice(median(sorted))
                .maxPrice(sorted.get(sorted.size() - 1))
                .onSaleCount(onSaleCount != null ? onSaleCount : sorted.size())
                .source("kongfz")
                .capturedAt(LocalDateTime.now())
                .build();
        saveSnapshot(info);
        cache(info);
        log.info("爬虫回填 isbn={} min={} median={} max={} 在售={}",
                isbn13, info.getMinPrice(), info.getMedianPrice(), info.getMaxPrice(), info.getOnSaleCount());
    }

    /** 中位价：偶数个取中间两数均值，保留2位 */
    private static BigDecimal median(List<BigDecimal> sorted) {
        int n = sorted.size();
        if (n % 2 == 1) {
            return sorted.get(n / 2);
        }
        return sorted.get(n / 2 - 1).add(sorted.get(n / 2))
                .divide(BigDecimal.valueOf(2), 2, RoundingMode.HALF_UP);
    }

    private void saveSnapshot(PriceInfo info) {
        PriceSnapshot snapshot = new PriceSnapshot();
        snapshot.setIsbn13(info.getIsbn13());
        snapshot.setMinPrice(info.getMinPrice());
        snapshot.setMedianPrice(info.getMedianPrice());
        snapshot.setMaxPrice(info.getMaxPrice());
        snapshot.setOnSaleCount(info.getOnSaleCount());
        snapshot.setSource(info.getSource());
        snapshot.setCapturedAt(info.getCapturedAt());
        snapshotMapper.insert(snapshot);
    }

    private void cache(PriceInfo info) {
        redis.opsForValue().set(CACHE_KEY_PREFIX + info.getIsbn13(), JSONUtil.toJsonStr(info), cacheTtl);
    }

    private PriceInfo fromSnapshot(PriceSnapshot s) {
        return PriceInfo.builder()
                .isbn13(s.getIsbn13())
                .minPrice(s.getMinPrice()).medianPrice(s.getMedianPrice()).maxPrice(s.getMaxPrice())
                .onSaleCount(s.getOnSaleCount())
                .source(s.getSource())
                .capturedAt(s.getCapturedAt())
                .build();
    }

    private PriceInfoVO toVO(PriceInfo info) {
        boolean stale = info.getCapturedAt() == null
                || info.getCapturedAt().isBefore(LocalDateTime.now().minusDays(staleDays));
        return PriceInfoVO.builder()
                .minPrice(info.getMinPrice())
                .medianPrice(info.getMedianPrice())
                .onSaleCount(info.getOnSaleCount())
                .capturedAt(info.getCapturedAt())
                .stale(stale)
                .build();
    }
}
