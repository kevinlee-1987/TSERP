package com.tserp.wms.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.mapper.BookItemMapper;
import com.tserp.wms.service.BookItemService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Optional;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class BookItemServiceImpl implements BookItemService {

    private final BookItemMapper bookItemMapper;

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
        // TODO(T3.1): 此处触发聚合链接自动补货事件（03文档6.7）
    }
}
