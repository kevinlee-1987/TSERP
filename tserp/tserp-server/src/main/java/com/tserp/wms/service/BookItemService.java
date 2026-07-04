package com.tserp.wms.service;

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
}
