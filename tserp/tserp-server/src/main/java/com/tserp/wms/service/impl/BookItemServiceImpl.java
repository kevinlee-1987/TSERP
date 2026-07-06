package com.tserp.wms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.event.ItemInStockEvent;
import com.tserp.wms.mapper.BookItemMapper;
import com.tserp.wms.service.BookItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.Optional;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class BookItemServiceImpl implements BookItemService {

    private final BookItemMapper bookItemMapper;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    public void create(BookItem item) {
        bookItemMapper.insert(item);
    }

    @Override
    public Optional<BookItem> findByCode(String itemCode) {
        return Optional.ofNullable(bookItemMapper.selectOne(
                Wrappers.<BookItem>lambdaQuery().eq(BookItem::getItemCode, itemCode)));
    }

    @Override
    public Optional<BookItem> findById(Long id) {
        return Optional.ofNullable(bookItemMapper.selectById(id));
    }

    @Override
    public void bindLocation(Long itemId, Long locationId) {
        BookItem item = bookItemMapper.selectById(itemId);
        if (item == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "图书实例不存在");
        }
        if (!BookItemStatus.INBOUND.name().equals(item.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR,
                    "当前状态 " + item.getStatus() + " 不可上架绑位（仅待上架可绑）");
        }
        BookItem update = new BookItem();
        update.setId(itemId);
        update.setLocationId(locationId);
        update.setStatus(BookItemStatus.IN_STOCK.name());
        bookItemMapper.updateById(update);
        // 聚合链接自动补货触发点（03 文档 6.7），product 模块监听
        eventPublisher.publishEvent(new ItemInStockEvent(item.getIsbn13(), item.getConditionGrade()));
    }

    @Override
    public boolean tryLock(Long itemId) {
        int updated = bookItemMapper.update(null, Wrappers.<BookItem>lambdaUpdate()
                .set(BookItem::getStatus, BookItemStatus.LOCKED.name())
                .eq(BookItem::getId, itemId)
                .eq(BookItem::getStatus, BookItemStatus.IN_STOCK.name()));
        return updated > 0;
    }

    @Override
    public java.util.List<BookItem> listInStockFifo(String isbn13, String conditionGrade) {
        return bookItemMapper.selectList(Wrappers.<BookItem>lambdaQuery()
                .eq(BookItem::getIsbn13, isbn13)
                .eq(BookItem::getConditionGrade, conditionGrade)
                .eq(BookItem::getStatus, BookItemStatus.IN_STOCK.name())
                .orderByAsc(BookItem::getInboundAt, BookItem::getId));
    }

    @Override
    public boolean markSold(Long itemId) {
        return bookItemMapper.update(null, Wrappers.<BookItem>lambdaUpdate()
                .set(BookItem::getStatus, BookItemStatus.SOLD.name())
                .set(BookItem::getLocationId, null)
                .eq(BookItem::getId, itemId)
                .eq(BookItem::getStatus, BookItemStatus.LOCKED.name())) > 0;
    }

    @Override
    public boolean receiveReturn(Long itemId) {
        return bookItemMapper.update(null, Wrappers.<BookItem>lambdaUpdate()
                .set(BookItem::getStatus, BookItemStatus.RETURN_CHECK.name())
                .eq(BookItem::getId, itemId)
                .eq(BookItem::getStatus, BookItemStatus.SOLD.name())) > 0;
    }

    @Override
    public boolean recheckResale(Long itemId, String newConditionGrade) {
        var update = Wrappers.<BookItem>lambdaUpdate()
                .set(BookItem::getStatus, BookItemStatus.INBOUND.name())
                .eq(BookItem::getId, itemId)
                .eq(BookItem::getStatus, BookItemStatus.RETURN_CHECK.name());
        if (newConditionGrade != null && !newConditionGrade.isBlank()) {
            update.set(BookItem::getConditionGrade, newConditionGrade);
        }
        return bookItemMapper.update(null, update) > 0;
    }

    @Override
    public boolean recheckScrap(Long itemId) {
        return bookItemMapper.update(null, Wrappers.<BookItem>lambdaUpdate()
                .set(BookItem::getStatus, BookItemStatus.SCRAP.name())
                .set(BookItem::getLocationId, null)
                .eq(BookItem::getId, itemId)
                .eq(BookItem::getStatus, BookItemStatus.RETURN_CHECK.name())) > 0;
    }

    @Override
    public long countByStatus(BookItemStatus status) {
        return bookItemMapper.selectCount(
                Wrappers.<BookItem>lambdaQuery().eq(BookItem::getStatus, status.name()));
    }

    @Override
    public long countInboundToday() {
        return bookItemMapper.selectCount(
                Wrappers.<BookItem>lambdaQuery().ge(BookItem::getCreatedAt, LocalDate.now().atStartOfDay()));
    }
}
