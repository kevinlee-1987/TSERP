package com.tserp.channel.service;

import cn.hutool.core.text.CharSequenceUtil;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.api.enums.ListingMode;
import com.tserp.api.enums.ListingStatus;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.Alibaba1688Adapter;
import com.tserp.channel.adapter.PublishResult;
import com.tserp.channel.adapter.ali.Ali1688Properties;
import com.tserp.channel.adapter.ali.Ali1688PublishForm;
import com.tserp.channel.entity.ChannelPublishConfig;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.mapper.ChannelPublishConfigMapper;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.product.entity.Listing;
import com.tserp.product.mapper.ListingMapper;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemImageService;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;

/**
 * 1688 发布编辑器编排：按书目预填 {@link Ali1688PublishForm}（ERP 字段一一映射）、发布、建 Listing、
 * 记住 per-ISBN 的类目 + 字段（{@link ChannelPublishConfig}）。
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class Ali1688PublishService {

    private static final String CHANNEL = "ALIBABA_1688";

    private final Alibaba1688Adapter adapter;
    private final ChannelGateway channelGateway;
    private final BookCatalogService catalogService;
    private final BookItemService bookItemService;
    private final BookItemImageService bookItemImageService;
    private final StockQueryService stockQueryService;
    private final ChannelPublishConfigMapper configMapper;
    private final ListingMapper listingMapper;
    private final Ali1688Properties props;

    /** 编辑器预填：按书目 + 模式组装 form，叠加记住的类目/字段。 */
    public Ali1688PublishForm resolveForm(String isbn13, String mode, String grade, Long bookItemId, Long categoryId) {
        ChannelPublishConfig saved = loadConfig(isbn13);
        Long catId = categoryId;
        if (catId == null && saved != null) {
            catId = saved.getCategoryId();
        }
        if (catId == null) {
            catId = props.getDefaultCategoryId();
        }
        BookCatalog book = catalogService.matchByIsbn(isbn13).orElse(null);

        String g = grade;
        BigDecimal price = null;
        int qty;
        List<String> images = new ArrayList<>();
        if (ListingMode.SINGLE.name().equals(mode) && bookItemId != null) {
            BookItem item = bookItemService.findById(bookItemId).orElse(null);
            if (item != null) {
                g = item.getConditionGrade();
                price = item.getListPrice() != null ? item.getListPrice() : item.getRefPrice();
            }
            qty = 1;
            images = new ArrayList<>(bookItemImageService.mainUrls(bookItemId));
        } else {
            qty = stockQueryService.countInStockByGrade(isbn13).getOrDefault(g, 0);
        }
        if (images.isEmpty() && book != null && CharSequenceUtil.isNotBlank(book.getCoverUrl())) {
            images.add(book.getCoverUrl());
        }

        Ali1688PublishForm form = new Ali1688PublishForm();
        form.setCategoryId(catId);
        form.setConditionGrade(g);
        form.setTitle(book != null && CharSequenceUtil.isNotBlank(book.getTitle()) ? book.getTitle() : isbn13);
        form.setPrice(price);
        form.setQty(qty);
        form.setImages(images);
        form.setWeightG(props.getDefaultWeightG());
        form.setLengthCm(props.getDefaultLengthCm());
        form.setWidthCm(props.getDefaultWidthCm());
        form.setHeightCm(props.getDefaultHeightCm());
        form.setSendAddressId(props.getSendAddressId());
        form.setFreightTemplateId(props.getFreightTemplateId());
        if (catId != null) {
            form.setCatProp(new LinkedHashMap<>(adapter.resolveCatProp(catId, isbn13, g).catProp()));
        }
        // 叠加记住的「粘性」字段（类目属性手改值 + 件重尺 + 发货地址 + 发货时间），不覆盖 price/qty/images
        if (saved != null && CharSequenceUtil.isNotBlank(saved.getPayloadJson())) {
            Ali1688PublishForm ov = JSONUtil.toBean(saved.getPayloadJson(), Ali1688PublishForm.class);
            applySticky(form, ov);
        }
        return form;
    }

    /** 编辑器渲染用的类目 schema 元数据（catProps + 发货地址选项）。 */
    public java.util.Map<String, Object> schema(long catId) {
        return adapter.dumpCategorySchema(catId);
    }

    /** 发布：记住类目/字段 → 建品 → 成功则建/更 Listing。 */
    @Transactional(rollbackFor = Exception.class)
    public PublishResult publish(String isbn13, String mode, String grade, Long bookItemId, Ali1688PublishForm form) {
        saveConfig(isbn13, form);
        PublishResult result = adapter.publishForm(form, isbn13);
        if (result.isSuccess()) {
            upsertListing(isbn13, mode, grade, bookItemId, form, result.getChannelItemId());
        }
        return result;
    }

    private ChannelPublishConfig loadConfig(String isbn13) {
        return configMapper.selectOne(Wrappers.<ChannelPublishConfig>lambdaQuery()
                .eq(ChannelPublishConfig::getChannel, CHANNEL)
                .eq(ChannelPublishConfig::getIsbn13, isbn13)
                .last("LIMIT 1"));
    }

    private void saveConfig(String isbn13, Ali1688PublishForm form) {
        ChannelPublishConfig cfg = loadConfig(isbn13);
        if (cfg == null) {
            cfg = new ChannelPublishConfig();
            cfg.setChannel(CHANNEL);
            cfg.setIsbn13(isbn13);
        }
        cfg.setCategoryId(form.getCategoryId());
        cfg.setPayloadJson(JSONUtil.toJsonStr(form));
        if (cfg.getId() == null) {
            configMapper.insert(cfg);
        } else {
            configMapper.updateById(cfg);
        }
    }

    /** 只把「粘性」字段从记忆叠加到新预填（类目属性/件重尺/发货地址/发货时间/运费）。 */
    private void applySticky(Ali1688PublishForm form, Ali1688PublishForm ov) {
        if (ov.getCatProp() != null && !ov.getCatProp().isEmpty()) {
            form.setCatProp(ov.getCatProp());
        }
        if (ov.getWeightG() != null) {
            form.setWeightG(ov.getWeightG());
        }
        if (ov.getLengthCm() != null) {
            form.setLengthCm(ov.getLengthCm());
        }
        if (ov.getWidthCm() != null) {
            form.setWidthCm(ov.getWidthCm());
        }
        if (ov.getHeightCm() != null) {
            form.setHeightCm(ov.getHeightCm());
        }
        if (ov.getSendAddressId() != null) {
            form.setSendAddressId(ov.getSendAddressId());
        }
        if (ov.getFreightTemplateId() != null) {
            form.setFreightTemplateId(ov.getFreightTemplateId());
        }
        if (ov.getDeliveryTime() != null) {
            form.setDeliveryTime(ov.getDeliveryTime());
        }
    }

    private void upsertListing(String isbn13, String mode, String grade, Long bookItemId,
                               Ali1688PublishForm form, String offerId) {
        ChannelShop shop = channelGateway.enabledShop(CHANNEL)
                .orElseThrow(() -> new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 无启用店铺"));
        String g = ListingMode.SINGLE.name().equals(mode) ? form.getConditionGrade() : grade;
        Listing listing = new Listing();
        listing.setMode(mode);
        listing.setIsbn13(isbn13);
        listing.setConditionGrade(g);
        listing.setBookItemId(bookItemId);
        listing.setChannel(CHANNEL);
        listing.setShopId(shop.getId());
        listing.setChannelItemId(offerId);
        listing.setTitle(form.getTitle());
        listing.setPrice(form.getPrice());
        listing.setQty(form.getQty());
        listing.setImages(JSONUtil.toJsonStr(form.getImages()));
        listing.setStatus(ListingStatus.ON_SALE.name());
        listing.setSyncedAt(LocalDateTime.now());
        listingMapper.insert(listing);
        log.info("[1688] Listing 落库 offerId={} isbn={} mode={}", offerId, isbn13, mode);
    }
}
