package com.tserp.product.sync;

import lombok.Builder;
import lombok.Data;

/**
 * 防超卖联动事件（03 文档 6.2 STOCK_SYNC_EVENT）
 *
 * @author tserp
 */
@Data
@Builder
public class StockSyncEvent {

    public enum Type {
        /** 聚合链接可售数变化（出单/补货/超卖归零） */
        AGGR_SYNC,
        /** 单册链接售出（售出渠道 SOLD_OUT，其余渠道下架） */
        SINGLE_SOLD
    }

    private Type type;
    private String isbn13;
    private String conditionGrade;

    /** SINGLE_SOLD：售出的 listing id */
    private Long soldListingId;

    // 注意：事件不携带可售数 —— 并发事务下发布时的快照不可信，消费端处理时重算
}
