package com.tserp.pricing.job;

import com.tserp.catalog.service.BookCatalogService;
import com.tserp.pricing.mapper.PriceSnapshotMapper;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * 价格刷新任务（03 文档 6.3）：
 * 1) 队列消费者：常驻轮询抓取队列（高优先级先出），逐个调价格源刷新；
 * 2) 夜间预抓：在库 ISBN 去重后批量入低优先级队列（默认凌晨2点，可配）。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class PriceRefreshJob {

    private final PriceFetchQueue fetchQueue;
    private final PriceService priceService;
    private final StockQueryService stockQueryService;
    private final BookCatalogService catalogService;
    private final PriceSnapshotMapper snapshotMapper;

    /** 外部爬虫插件(T1.2b)启用时，队列改由插件经 /api/open/spider/next 消费，进程内 Mock 消费停用 */
    @Value("${tserp.price-source.crawler.enabled:false}")
    private boolean crawlerEnabled;

    /** 每日全书目预抓：快照早于此天数(或缺失)才重爬 */
    @Value("${tserp.price-source.enrich.refresh-days:7}")
    private int enrichRefreshDays;

    /**
     * 队列消费者。fixedDelay 控制消费节奏（Mock 阶段 500ms/条；
     * 真实第三方按次计费时由 provider.available() 的额度控制兜底）。
     */
    @Scheduled(fixedDelayString = "${tserp.price-source.consume-interval-ms:500}")
    public void consumeQueue() {
        if (crawlerEnabled) {
            // 队列交由浏览器插件消费，进程内不再拉取
            return;
        }
        String isbn = fetchQueue.poll();
        if (isbn == null) {
            return;
        }
        boolean ok = priceService.refresh(isbn).isPresent();
        log.info("价格抓取 isbn={} 结果={}, 队列剩余={}", isbn, ok ? "成功" : "未收录/失败", fetchQueue.pendingCount());
    }

    /** 每日全书目预抓（默认凌晨2点）：缺价或过期(>refresh-days) 的 ISBN 入低优先级队列，交插件抓 */
    @Scheduled(cron = "${tserp.price-source.nightly-cron:0 0 2 * * ?}")
    public void nightlyRefresh() {
        enrichDaily();
    }

    /**
     * 全书目预抓：book_catalog 全部 ISBN 中，快照缺失或早于 refresh-days 天的入队。
     * 新鲜快照跳过，避免每日重爬浪费请求。
     *
     * @return 本次入队的 ISBN 数
     */
    public int enrichDaily() {
        List<String> all = catalogService.listAllIsbn();
        Set<String> fresh = new HashSet<>(
                snapshotMapper.freshIsbns(LocalDateTime.now().minusDays(enrichRefreshDays)));
        int enqueued = 0;
        for (String isbn : all) {
            if (!fresh.contains(isbn)) {
                fetchQueue.enqueueLow(isbn);
                enqueued++;
            }
        }
        log.info("全书目价格预抓: 书目 {} 本, 新鲜快照 {} 本, 本次入队 {} 本(缺价/过期), 队列剩余 {}",
                all.size(), fresh.size(), enqueued, fetchQueue.pendingCount());
        return enqueued;
    }

    /**
     * 手动触发入口（Admin 接口调用）：在库 ISBN 无条件入队（人工强制刷新用）。
     *
     * @return 本次入队的 ISBN 数
     */
    public int trigger() {
        List<String> isbnList = stockQueryService.listInStockIsbn();
        isbnList.forEach(fetchQueue::enqueueLow);
        log.info("在库价格预抓触发: 在库 ISBN {} 个已入低优先级队列", isbnList.size());
        return isbnList.size();
    }
}
