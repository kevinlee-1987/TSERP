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

import java.util.List;
import java.util.Map;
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
        // ISBN+品相 维度的在库/锁定计数由 SQL GROUP BY + LIMIT 完成，仅本页取库位分布，避免全量入内存
        String kw = CharSequenceUtil.isBlank(keyword) ? null : keyword;
        long offset = (current - 1) * size;

        List<Map<String, Object>> aggRows = bookItemMapper.aggregatePage(kw, offset, size);
        long total = bookItemMapper.aggregateGroupCount(kw);

        List<String> isbns = aggRows.stream()
                .map(r -> (String) r.get("isbn13")).distinct().toList();

        // 本页 ISBN 的库位分布，按 (isbn, 品相) 归组
        record Key(String isbn, String grade) {
        }
        Map<Key, List<StockAggVO.LocationCount>> distByKey = isbns.isEmpty() ? Map.of()
                : bookItemMapper.locationDist(isbns).stream().collect(Collectors.groupingBy(
                        d -> new Key((String) d.get("isbn13"), (String) d.get("conditionGrade")),
                        Collectors.mapping(d -> StockAggVO.LocationCount.builder()
                                .locationCode((String) d.get("locationCode"))
                                .count(asLong(d.get("cnt")))
                                .build(), Collectors.toList())));

        List<StockAggVO> pageRows = aggRows.stream()
                .map(r -> {
                    String isbn = (String) r.get("isbn13");
                    String grade = (String) r.get("conditionGrade");
                    return StockAggVO.builder()
                            .isbn13(isbn)
                            .conditionGrade(grade)
                            .inStockCount(asLong(r.get("inStockCount")))
                            .lockedCount(asLong(r.get("lockedCount")))
                            .locationDist(distByKey.getOrDefault(new Key(isbn, grade), List.of()))
                            .title(catalogService.matchTitleOnly(isbn).orElse(null))
                            .build();
                })
                .toList();

        return new PageVO<>(pageRows, total, current, size);
    }

    /** SUM/COUNT 聚合列 JDBC 可能返回 BigDecimal/Long，统一取 long */
    private static long asLong(Object v) {
        return v == null ? 0L : ((Number) v).longValue();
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
