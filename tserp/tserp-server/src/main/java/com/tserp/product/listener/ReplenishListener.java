package com.tserp.product.listener;

import com.tserp.product.sync.StockSyncPublisher;
import com.tserp.wms.event.ItemInStockEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 聚合链接自动补货监听（03 文档 6.7）：
 * 上架绑位/退货重上架 → 发 STOCK_SYNC_EVENT，消费端重算可售数并对已有链接
 * 加库存/恢复上架。⇒ 按吨收书场景重复 ISBN 只需上架一次。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReplenishListener {

    private final StockSyncPublisher stockSyncPublisher;

    @EventListener
    public void onItemInStock(ItemInStockEvent event) {
        try {
            stockSyncPublisher.publishAggrSync(event.isbn13(), event.conditionGrade());
        } catch (Exception e) {
            // 事件发布失败不影响绑位主流程
            log.error("补货事件发布异常 {}({}): {}", event.isbn13(), event.conditionGrade(), e.getMessage());
        }
    }
}
