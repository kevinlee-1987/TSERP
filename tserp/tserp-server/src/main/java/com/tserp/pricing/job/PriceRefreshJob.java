package com.tserp.pricing.job;

import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.List;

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

    /** 外部爬虫插件(T1.2b)启用时，队列改由插件经 /api/open/spider/next 消费，进程内 Mock 消费停用 */
    @Value("${tserp.price-source.crawler.enabled:false}")
    private boolean crawlerEnabled;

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

    /** 夜间批量预抓在库 ISBN */
    @Scheduled(cron = "${tserp.price-source.nightly-cron:0 0 2 * * ?}")
    public void nightlyRefresh() {
        trigger();
    }

    /**
     * 手动触发入口（Admin 接口调用）
     *
     * @return 本次入队的 ISBN 数
     */
    public int trigger() {
        List<String> isbnList = stockQueryService.listInStockIsbn();
        isbnList.forEach(fetchQueue::enqueueLow);
        log.info("夜间价格预抓触发: 在库 ISBN {} 个已入低优先级队列", isbnList.size());
        return isbnList.size();
    }
}
