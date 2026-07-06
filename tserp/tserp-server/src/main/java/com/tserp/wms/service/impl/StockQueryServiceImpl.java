package com.tserp.wms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.mapper.BookItemMapper;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class StockQueryServiceImpl implements StockQueryService {

    private final BookItemMapper bookItemMapper;

    @Override
    public List<String> listInStockIsbn() {
        return bookItemMapper.selectObjs(
                        Wrappers.<BookItem>query()
                                .select("DISTINCT isbn13")
                                .eq("status", BookItemStatus.IN_STOCK.name()))
                .stream().map(Object::toString).toList();
    }

    @Override
    public Map<String, Integer> countInStockByGrade(String isbn13) {
        return bookItemMapper.selectList(
                        Wrappers.<BookItem>lambdaQuery()
                                .eq(BookItem::getIsbn13, isbn13)
                                .eq(BookItem::getStatus, BookItemStatus.IN_STOCK.name()))
                .stream()
                .collect(Collectors.groupingBy(
                        BookItem::getConditionGrade,
                        Collectors.summingInt(i -> 1)));
    }

    @Override
    public List<BookItem> listPriceableItems() {
        return bookItemMapper.selectList(Wrappers.<BookItem>lambdaQuery()
                .in(BookItem::getStatus, BookItemStatus.INBOUND.name(), BookItemStatus.IN_STOCK.name()));
    }

    @Override
    public void updateRefPrice(Long itemId, java.math.BigDecimal refPrice) {
        BookItem update = new BookItem();
        update.setId(itemId);
        update.setRefPrice(refPrice);
        bookItemMapper.updateById(update);
    }

    @Override
    public List<BookItem> listInStockItems() {
        return bookItemMapper.selectList(Wrappers.<BookItem>lambdaQuery()
                .eq(BookItem::getStatus, BookItemStatus.IN_STOCK.name()));
    }

    @Override
    public List<Long> listItemIdsByBatch(Long purchaseBatchId) {
        return bookItemMapper.selectObjs(Wrappers.<BookItem>query()
                        .select("id")
                        .eq("purchase_batch_id", purchaseBatchId)
                        .orderByAsc("id"))
                .stream().map(o -> Long.valueOf(o.toString())).toList();
    }

    @Override
    public void updateCostAllocated(java.util.Collection<Long> itemIds, java.math.BigDecimal cost) {
        if (itemIds.isEmpty()) {
            return;
        }
        BookItem update = new BookItem();
        update.setCostAllocated(cost);
        bookItemMapper.update(update, Wrappers.<BookItem>lambdaQuery().in(BookItem::getId, itemIds));
    }

    @Override
    public List<com.tserp.api.dto.purchase.BatchValueStat> aggregateByBatch(java.util.Collection<Long> batchIds) {
        if (batchIds == null || batchIds.isEmpty()) {
            return List.of();
        }
        return bookItemMapper.aggregateValueByBatch(batchIds);
    }
}
