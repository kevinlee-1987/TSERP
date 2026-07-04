package com.tserp.wms.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wms.ItemDetailVO;
import com.tserp.api.dto.wms.StockAggVO;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.api.enums.StockAction;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.entity.Location;
import com.tserp.wms.entity.StockLog;
import com.tserp.wms.mapper.BookItemMapper;
import com.tserp.wms.mapper.LocationMapper;
import com.tserp.wms.mapper.StockLogMapper;
import com.tserp.wms.service.StockLogService;
import com.tserp.wms.service.StockViewService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class StockViewServiceImpl implements StockViewService {

    private final BookItemMapper bookItemMapper;
    private final LocationMapper locationMapper;
    private final StockLogMapper stockLogMapper;
    private final StockLogService stockLogService;
    private final BookCatalogService catalogService;

    @Override
    public PageVO<StockAggVO> aggregatePage(long current, long size, String keyword) {
        // 库存量级=在库册数，内存分组可支撑日万册规模；数据量再涨换 SQL GROUP BY
        List<BookItem> items = bookItemMapper.selectList(Wrappers.<BookItem>lambdaQuery()
                .in(BookItem::getStatus, BookItemStatus.IN_STOCK.name(), BookItemStatus.LOCKED.name())
                .eq(CharSequenceUtil.isNotBlank(keyword), BookItem::getIsbn13, keyword));

        Map<Long, String> locationCodes = locationCodeMap();

        record Key(String isbn, String grade) {
        }
        Map<Key, List<BookItem>> grouped = items.stream()
                .collect(Collectors.groupingBy(i -> new Key(i.getIsbn13(), i.getConditionGrade())));

        List<StockAggVO> rows = grouped.entrySet().stream()
                .map(e -> {
                    List<BookItem> group = e.getValue();
                    Map<String, Long> dist = group.stream()
                            .filter(i -> i.getLocationId() != null)
                            .collect(Collectors.groupingBy(
                                    i -> locationCodes.getOrDefault(i.getLocationId(), "?"),
                                    Collectors.counting()));
                    return StockAggVO.builder()
                            .isbn13(e.getKey().isbn())
                            .conditionGrade(e.getKey().grade())
                            .inStockCount(group.stream()
                                    .filter(i -> BookItemStatus.IN_STOCK.name().equals(i.getStatus())).count())
                            .lockedCount(group.stream()
                                    .filter(i -> BookItemStatus.LOCKED.name().equals(i.getStatus())).count())
                            .locationDist(dist.entrySet().stream()
                                    .map(d -> StockAggVO.LocationCount.builder()
                                            .locationCode(d.getKey()).count(d.getValue()).build())
                                    .sorted(Comparator.comparing(StockAggVO.LocationCount::getLocationCode))
                                    .toList())
                            .build();
                })
                .sorted(Comparator.comparing(StockAggVO::getIsbn13)
                        .thenComparing(StockAggVO::getConditionGrade))
                .toList();

        // 书名批量补全
        rows.forEach(row -> catalogService.matchTitleOnly(row.getIsbn13()).ifPresent(row::setTitle));

        long total = rows.size();
        List<StockAggVO> pageRows = rows.stream()
                .skip((current - 1) * size).limit(size).toList();
        return new PageVO<>(pageRows, total, current, size);
    }

    @Override
    public List<ItemDetailVO> listItems(String isbn13, String conditionGrade) {
        Map<Long, String> locationCodes = locationCodeMap();
        return bookItemMapper.selectList(Wrappers.<BookItem>lambdaQuery()
                        .eq(BookItem::getIsbn13, isbn13)
                        .eq(BookItem::getConditionGrade, conditionGrade)
                        .in(BookItem::getStatus,
                                BookItemStatus.IN_STOCK.name(), BookItemStatus.LOCKED.name())
                        .orderByAsc(BookItem::getInboundAt))
                .stream().map(i -> toDetail(i, locationCodes, false)).toList();
    }

    @Override
    public ItemDetailVO itemDetail(String itemCode) {
        BookItem item = bookItemMapper.selectOne(
                Wrappers.<BookItem>lambdaQuery().eq(BookItem::getItemCode, itemCode));
        if (item == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "图书码不存在: " + itemCode);
        }
        return toDetail(item, locationCodeMap(), true);
    }

    @Override
    public void move(String itemCode, String toLocationCode, Long operatorId) {
        BookItem item = bookItemMapper.selectOne(
                Wrappers.<BookItem>lambdaQuery().eq(BookItem::getItemCode, itemCode));
        if (item == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "图书码不存在: " + itemCode);
        }
        if (!BookItemStatus.IN_STOCK.name().equals(item.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR,
                    "当前状态 " + item.getStatus() + " 不可移库（仅在库可移）");
        }
        Location target = locationMapper.selectOne(
                Wrappers.<Location>lambdaQuery().eq(Location::getCode, toLocationCode));
        if (target == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "库位码不存在: " + toLocationCode);
        }
        Long from = item.getLocationId();
        BookItem update = new BookItem();
        update.setId(item.getId());
        update.setLocationId(target.getId());
        bookItemMapper.updateById(update);
        stockLogService.record(itemCode, StockAction.MOVE, from, target.getId(), operatorId, null);
    }

    private Map<Long, String> locationCodeMap() {
        return locationMapper.selectList(null).stream()
                .collect(Collectors.toMap(Location::getId, Location::getCode));
    }

    private ItemDetailVO toDetail(BookItem item, Map<Long, String> locationCodes, boolean withLogs) {
        List<ItemDetailVO.StockLogVO> logs = withLogs
                ? stockLogMapper.selectList(Wrappers.<StockLog>lambdaQuery()
                        .eq(StockLog::getItemCode, item.getItemCode())
                        .orderByAsc(StockLog::getId))
                .stream().map(l -> ItemDetailVO.StockLogVO.builder()
                        .action(l.getAction())
                        .fromLocationCode(l.getFromLocationId() == null ? null
                                : locationCodes.get(l.getFromLocationId()))
                        .toLocationCode(l.getToLocationId() == null ? null
                                : locationCodes.get(l.getToLocationId()))
                        .operatorId(l.getOperatorId())
                        .refNo(l.getRefNo())
                        .createdAt(l.getCreatedAt())
                        .build())
                .toList()
                : null;

        return ItemDetailVO.builder()
                .id(item.getId())
                .itemCode(item.getItemCode())
                .isbn13(item.getIsbn13())
                .title(catalogService.matchTitleOnly(item.getIsbn13()).orElse(null))
                .conditionGrade(item.getConditionGrade())
                .defectTags(item.getDefectTags() == null ? List.of()
                        : JSONUtil.toList(item.getDefectTags(), String.class))
                .status(item.getStatus())
                .locationCode(item.getLocationId() == null ? null
                        : locationCodes.get(item.getLocationId()))
                .costAllocated(item.getCostAllocated())
                .refPrice(item.getRefPrice())
                .listPrice(item.getListPrice())
                .inboundAt(item.getInboundAt())
                .logs(logs)
                .build();
    }
}
