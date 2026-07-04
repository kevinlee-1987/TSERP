package com.tserp.product.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.listing.ListingVO;
import com.tserp.api.dto.listing.PendingListingVO;
import com.tserp.api.dto.listing.PublishRequest;
import com.tserp.api.enums.BookItemStatus;
import com.tserp.api.enums.ConditionGrade;
import com.tserp.api.enums.ListingMode;
import com.tserp.api.enums.ListingStatus;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.ChannelAdapter;
import com.tserp.channel.adapter.PublishCommand;
import com.tserp.channel.adapter.PublishResult;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.util.IsbnUtil;
import com.tserp.product.entity.Listing;
import com.tserp.product.mapper.ListingMapper;
import com.tserp.product.service.ListingService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class ListingServiceImpl implements ListingService {

    /** 活跃状态：占用「渠道+ISBN+品相」唯一位的链接 */
    private static final List<String> ACTIVE_STATUSES = List.of(
            ListingStatus.DRAFT.name(), ListingStatus.PENDING.name(),
            ListingStatus.ON_SALE.name(), ListingStatus.SOLD_OUT.name());

    private static final String DEFAULT_TITLE_TEMPLATE = "{title} {grade} 二手正版";

    private final ListingMapper listingMapper;
    private final ChannelGateway channelGateway;
    private final BookCatalogService catalogService;
    private final StockQueryService stockQueryService;
    private final BookItemService bookItemService;

    /** 参考价达到该阈值的组合建议单册单链接 */
    @Value("${tserp.listing.single-price-threshold:50}")
    private BigDecimal singlePriceThreshold;

    @Override
    public List<ListingVO> publish(PublishRequest req) {
        return ListingMode.SINGLE.name().equals(req.getMode())
                ? publishSingle(req)
                : publishAggr(req);
    }

    private List<ListingVO> publishAggr(PublishRequest req) {
        if (CharSequenceUtil.isBlank(req.getIsbn13()) || CharSequenceUtil.isBlank(req.getConditionGrade())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "AGGR 模式必须提供 isbn13 与 conditionGrade");
        }
        String isbn13 = IsbnUtil.normalize(req.getIsbn13());
        String grade = validGrade(req.getConditionGrade());

        int avail = countInStock(isbn13, grade);
        if (avail <= 0) {
            throw new BizException(ErrorCode.PARAM_ERROR, "该 ISBN+品相 无在库库存，不能发布聚合链接");
        }

        Optional<BookCatalog> catalog = catalogService.matchByIsbn(isbn13);
        BigDecimal price = resolvePrice(req.getPrice(), isbn13, grade);
        String title = renderTitle(req.getTitleTemplate(),
                catalog.map(BookCatalog::getTitle).orElse(isbn13),
                catalog.map(BookCatalog::getAuthor).orElse(""), grade, isbn13);

        List<ListingVO> results = new ArrayList<>();
        for (String channel : req.getChannels()) {
            ChannelShop shop = requireShop(channel);
            // AGGR 唯一性 Service 层校验（DDL 注释约定）
            Long exists = listingMapper.selectCount(Wrappers.<Listing>lambdaQuery()
                    .eq(Listing::getMode, ListingMode.AGGR.name())
                    .eq(Listing::getChannel, channel)
                    .eq(Listing::getShopId, shop.getId())
                    .eq(Listing::getIsbn13, isbn13)
                    .eq(Listing::getConditionGrade, grade)
                    .in(Listing::getStatus, ACTIVE_STATUSES));
            if (exists > 0) {
                throw new BizException(ErrorCode.PARAM_ERROR,
                        String.format("渠道 %s 已存在 %s(%s) 的聚合链接，重复入库走自动补货", channel, isbn13, grade));
            }

            Listing listing = new Listing();
            listing.setMode(ListingMode.AGGR.name());
            listing.setIsbn13(isbn13);
            listing.setConditionGrade(grade);
            listing.setChannel(channel);
            listing.setShopId(shop.getId());
            listing.setTitle(title);
            listing.setPrice(price);
            listing.setQty(avail);
            fillPublishOutcome(listing, channel, PublishCommand.builder()
                    .isbn13(isbn13).title(title).conditionGrade(grade)
                    .price(price).qty(avail).build());
            listingMapper.insert(listing);
            results.add(toVO(listing));
        }
        return results;
    }

    private List<ListingVO> publishSingle(PublishRequest req) {
        if (req.getBookItemId() == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "SINGLE 模式必须提供 bookItemId");
        }
        BookItem item = bookItemService.findById(req.getBookItemId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书实例不存在"));
        if (!BookItemStatus.IN_STOCK.name().equals(item.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "仅在库册可单独上架，当前状态: " + item.getStatus());
        }

        Optional<BookCatalog> catalog = catalogService.matchByIsbn(item.getIsbn13());
        BigDecimal price = req.getPrice() != null ? req.getPrice() : item.getRefPrice();
        if (price == null) {
            throw new BizException(ErrorCode.PARAM_ERROR, "该册无参考价，请指定售价");
        }
        String title = renderTitle(req.getTitleTemplate(),
                catalog.map(BookCatalog::getTitle).orElse(item.getIsbn13()),
                catalog.map(BookCatalog::getAuthor).orElse(""),
                item.getConditionGrade(), item.getIsbn13());

        List<ListingVO> results = new ArrayList<>();
        for (String channel : req.getChannels()) {
            ChannelShop shop = requireShop(channel);
            Long exists = listingMapper.selectCount(Wrappers.<Listing>lambdaQuery()
                    .eq(Listing::getBookItemId, item.getId())
                    .eq(Listing::getChannel, channel)
                    .eq(Listing::getShopId, shop.getId())
                    .in(Listing::getStatus, ACTIVE_STATUSES));
            if (exists > 0) {
                throw new BizException(ErrorCode.PARAM_ERROR,
                        "该册在渠道 " + channel + " 已有活跃链接");
            }

            Listing listing = new Listing();
            listing.setMode(ListingMode.SINGLE.name());
            listing.setIsbn13(item.getIsbn13());
            listing.setConditionGrade(item.getConditionGrade());
            listing.setBookItemId(item.getId());
            listing.setChannel(channel);
            listing.setShopId(shop.getId());
            listing.setTitle(title);
            listing.setPrice(price);
            listing.setQty(1);
            fillPublishOutcome(listing, channel, PublishCommand.builder()
                    .isbn13(item.getIsbn13()).title(title).conditionGrade(item.getConditionGrade())
                    .price(price).qty(1).build());
            listingMapper.insert(listing);
            results.add(toVO(listing));
        }
        return results;
    }

    private void fillPublishOutcome(Listing listing, String channel, PublishCommand command) {
        try {
            PublishResult result = channelGateway.adapter(channel).publish(command);
            if (result.isSuccess()) {
                listing.setChannelItemId(result.getChannelItemId());
                listing.setStatus(result.isPendingManual()
                        ? ListingStatus.PENDING.name() : ListingStatus.ON_SALE.name());
                listing.setSyncedAt(LocalDateTime.now());
            } else {
                listing.setStatus(ListingStatus.FAILED.name());
                listing.setFailReason(result.getFailReason());
            }
        } catch (Exception e) {
            log.warn("渠道 {} 上架失败: {}", channel, e.getMessage());
            listing.setStatus(ListingStatus.FAILED.name());
            listing.setFailReason(e.getMessage());
        }
    }

    @Override
    public void offShelf(Long listingId) {
        Listing listing = listingMapper.selectById(listingId);
        if (listing == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "链接不存在");
        }
        if (listing.getChannelItemId() != null) {
            channelGateway.adapter(listing.getChannel()).offShelf(listing.getChannelItemId());
        }
        listing.setStatus(ListingStatus.OFF_SHELF.name());
        listing.setSyncedAt(LocalDateTime.now());
        listingMapper.updateById(listing);
    }

    @Override
    public int onItemInStock(String isbn13, String conditionGrade) {
        List<Listing> listings = listingMapper.selectList(Wrappers.<Listing>lambdaQuery()
                .eq(Listing::getMode, ListingMode.AGGR.name())
                .eq(Listing::getIsbn13, isbn13)
                .eq(Listing::getConditionGrade, conditionGrade)
                .in(Listing::getStatus, ListingStatus.ON_SALE.name(), ListingStatus.SOLD_OUT.name()));
        if (listings.isEmpty()) {
            // 无链接 → 组合自然出现在待上架队列（pending 为派生查询，无需显式入队）
            return 0;
        }
        int avail = countInStock(isbn13, conditionGrade);
        for (Listing listing : listings) {
            try {
                ChannelAdapter adapter = channelGateway.adapter(listing.getChannel());
                adapter.updateStock(listing.getChannelItemId(), avail);
                if (ListingStatus.SOLD_OUT.name().equals(listing.getStatus()) && avail > 0) {
                    listing.setStatus(ListingStatus.ON_SALE.name());
                    log.info("聚合链接 {} 补货恢复上架, avail={}", listing.getChannelItemId(), avail);
                }
                listing.setQty(avail);
                listing.setSyncedAt(LocalDateTime.now());
                listingMapper.updateById(listing);
            } catch (Exception e) {
                // 单渠道失败不阻塞其他渠道；重试与告警机制 T4.2 事件化时统一实现
                log.warn("补货同步失败 channel={} listing={}: {}",
                        listing.getChannel(), listing.getId(), e.getMessage());
            }
        }
        return listings.size();
    }

    @Override
    public PageVO<ListingVO> page(long current, long size, String channel, String status, String mode) {
        LambdaQueryWrapper<Listing> wrapper = Wrappers.<Listing>lambdaQuery()
                .eq(CharSequenceUtil.isNotBlank(channel), Listing::getChannel, channel)
                .eq(CharSequenceUtil.isNotBlank(status), Listing::getStatus, status)
                .eq(CharSequenceUtil.isNotBlank(mode), Listing::getMode, mode)
                .orderByDesc(Listing::getId);
        Page<Listing> page = listingMapper.selectPage(new Page<>(current, size), wrapper);
        return new PageVO<>(page.getRecords().stream().map(this::toVO).toList(),
                page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public Optional<Listing> findByChannelItemId(String channelItemId) {
        return Optional.ofNullable(listingMapper.selectOne(Wrappers.<Listing>lambdaQuery()
                .eq(Listing::getChannelItemId, channelItemId)
                .last("LIMIT 1")));
    }

    @Override
    public List<PendingListingVO> pending() {
        List<BookItem> inStock = stockQueryService.listInStockItems();

        record Key(String isbn, String grade) {
        }
        Map<Key, List<BookItem>> groups = inStock.stream()
                .collect(Collectors.groupingBy(i -> new Key(i.getIsbn13(), i.getConditionGrade())));

        return groups.entrySet().stream()
                .filter(e -> listingMapper.selectCount(Wrappers.<Listing>lambdaQuery()
                        .eq(Listing::getMode, ListingMode.AGGR.name())
                        .eq(Listing::getIsbn13, e.getKey().isbn())
                        .eq(Listing::getConditionGrade, e.getKey().grade())
                        .in(Listing::getStatus, ACTIVE_STATUSES)) == 0)
                .map(e -> {
                    BigDecimal maxRef = e.getValue().stream()
                            .map(BookItem::getRefPrice)
                            .filter(Objects::nonNull)
                            .max(Comparator.naturalOrder())
                            .orElse(null);
                    boolean single = maxRef != null && maxRef.compareTo(singlePriceThreshold) >= 0;
                    return PendingListingVO.builder()
                            .isbn13(e.getKey().isbn())
                            .title(catalogService.matchTitleOnly(e.getKey().isbn()).orElse(null))
                            .conditionGrade(e.getKey().grade())
                            .inStockCount((long) e.getValue().size())
                            .refPrice(maxRef)
                            .suggestMode((single ? ListingMode.SINGLE : ListingMode.AGGR).name())
                            .build();
                })
                .sorted(Comparator.comparing(PendingListingVO::getIsbn13)
                        .thenComparing(PendingListingVO::getConditionGrade))
                .toList();
    }

    private int countInStock(String isbn13, String grade) {
        return stockQueryService.countInStockByGrade(isbn13).getOrDefault(grade, 0);
    }

    private BigDecimal resolvePrice(BigDecimal requested, String isbn13, String grade) {
        if (requested != null) {
            return requested;
        }
        return stockQueryService.listInStockItems().stream()
                .filter(i -> i.getIsbn13().equals(isbn13) && i.getConditionGrade().equals(grade))
                .map(BookItem::getRefPrice)
                .filter(Objects::nonNull)
                .max(Comparator.naturalOrder())
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_ERROR, "组内无参考价，请指定售价"));
    }

    private String renderTitle(String template, String title, String author, String grade, String isbn13) {
        String tpl = CharSequenceUtil.isBlank(template) ? DEFAULT_TITLE_TEMPLATE : template;
        String gradeLabel;
        try {
            gradeLabel = ConditionGrade.valueOf(grade).getLabel();
        } catch (IllegalArgumentException e) {
            gradeLabel = grade;
        }
        return tpl.replace("{title}", Objects.requireNonNullElse(title, ""))
                .replace("{author}", Objects.requireNonNullElse(author, ""))
                .replace("{grade}", gradeLabel)
                .replace("{isbn}", isbn13)
                .trim();
    }

    private String validGrade(String grade) {
        try {
            return ConditionGrade.valueOf(grade).name();
        } catch (IllegalArgumentException e) {
            throw new BizException(ErrorCode.PARAM_ERROR, "非法品相码: " + grade);
        }
    }

    private ChannelShop requireShop(String channel) {
        return channelGateway.enabledShop(channel)
                .orElseThrow(() -> new BizException(ErrorCode.PARAM_ERROR, "渠道 " + channel + " 无启用店铺"));
    }

    private ListingVO toVO(Listing l) {
        return ListingVO.builder()
                .id(l.getId()).mode(l.getMode()).isbn13(l.getIsbn13()).title(l.getTitle())
                .conditionGrade(l.getConditionGrade()).bookItemId(l.getBookItemId())
                .channel(l.getChannel()).channelItemId(l.getChannelItemId())
                .price(l.getPrice()).qty(l.getQty()).status(l.getStatus())
                .failReason(l.getFailReason()).syncedAt(l.getSyncedAt()).createdAt(l.getCreatedAt())
                .build();
    }
}
