package com.tserp.wms.service;

import com.tserp.api.enums.BookItemStatus;
import com.tserp.wms.entity.BookItem;

import java.util.Optional;

/**
 * 图书实例写服务（book_item 归 wms 模块，外模块经此操作）
 *
 * @author tserp
 */
public interface BookItemService {

    void create(BookItem item);

    Optional<BookItem> findByCode(String itemCode);

    Optional<BookItem> findById(Long id);

    /**
     * 上架绑位：INBOUND → IN_STOCK 并落库位。
     * 此处是聚合链接自动补货(T3.1, 03文档6.7)的触发点。
     */
    void bindLocation(Long itemId, Long locationId);

    /**
     * 条件锁定：IN_STOCK → LOCKED（WHERE status='IN_STOCK' 条件更新，防超卖基础原语）
     *
     * @return false 表示已被并发锁走/状态不对
     */
    boolean tryLock(Long itemId);

    /** 同 ISBN+品相 在库册，按 inbound_at ASC（FIFO 分配依据，03 文档 6.2） */
    java.util.List<BookItem> listInStockFifo(String isbn13, String conditionGrade);

    /** 发货出库：LOCKED → SOLD，清库位（条件更新） */
    boolean markSold(Long itemId);

    /** 退货收货：SOLD → RETURN_CHECK */
    boolean receiveReturn(Long itemId);

    /**
     * 退货质检重上架：RETURN_CHECK → INBOUND（可降档品相），走正常绑位流程回库，
     * 绑位后自动触发补货/待上架（成本不变，03 文档 6.5）
     */
    boolean recheckResale(Long itemId, String newConditionGrade);

    /** 退货质检报废：RETURN_CHECK → SCRAP */
    boolean recheckScrap(Long itemId);

    /** 按状态计数（工作台统计用） */
    long countByStatus(BookItemStatus status);

    /** 今日入库册数（book_item 今日新建） */
    long countInboundToday();
}
