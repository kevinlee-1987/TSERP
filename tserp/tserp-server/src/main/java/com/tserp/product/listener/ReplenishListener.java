package com.tserp.product.listener;

import com.tserp.product.service.ListingService;
import com.tserp.wms.event.ItemInStockEvent;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

/**
 * 聚合链接自动补货监听（03 文档 6.7）：
 * 上架绑位/退货重上架 → 同 ISBN+品相 已有链接自动加库存/恢复上架。
 * ⇒ 按吨收书场景重复 ISBN 只需上架一次。
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ReplenishListener {

    private final ListingService listingService;

    @EventListener
    public void onItemInStock(ItemInStockEvent event) {
        try {
            int touched = listingService.onItemInStock(event.isbn13(), event.conditionGrade());
            if (touched > 0) {
                log.info("自动补货: {}({}) 已同步 {} 个渠道链接",
                        event.isbn13(), event.conditionGrade(), touched);
            }
        } catch (Exception e) {
            // 补货失败不影响绑位主流程；T4.2 事件化后有重试与告警
            log.error("自动补货异常 {}({}): {}", event.isbn13(), event.conditionGrade(), e.getMessage());
        }
    }
}
