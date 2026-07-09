package com.tserp.channel.adapter;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import cn.hutool.json.JSONArray;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.catalog.entity.BookCatalog;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.channel.adapter.ali.Ali1688OrderClient;
import com.tserp.channel.adapter.ali.Ali1688Properties;
import com.tserp.channel.adapter.ali.Ali1688PublishForm;
import com.tserp.channel.adapter.ali.Ali1688Schema;
import com.tserp.channel.adapter.ali.AliClient;
import com.tserp.channel.adapter.ali.BookCatPropMapper;
import com.tserp.channel.adapter.spi.Capability;
import com.tserp.channel.adapter.spi.ChannelAuthAdapter;
import com.tserp.channel.adapter.spi.LogisticsAdapter;
import com.tserp.channel.adapter.spi.OrderAdapter;
import com.tserp.channel.adapter.spi.ProductAdapter;
import com.tserp.channel.adapter.spi.StockAdapter;
import com.tserp.channel.entity.ChannelShop;
import com.tserp.channel.mapper.ChannelShopMapper;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.crypto.AesCipher;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Component;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Base64;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1688（阿里巴巴）渠道适配器。基于 {@link AliClient}（HMAC-SHA1 签名 + OAuth + 网关）。
 *
 * <p>凭证：从 channel_shop（channel='ALIBABA_1688', enabled=1）取 appKey/appSecret/accessToken，
 * appSecret/token AES 密文，调用前解密。
 *
 * <p>能力边界（已订购：新版商品管理 + 订单管理 解决方案，商家自用）：
 * <ul>
 *   <li>✅ 全字段建品 publish：图片银行 + 拉叶子类目 schema(getSchema) + 按书目元数据填 catProp
 *       (被拒 CHK_BASIC_ONEOF 按候选回退) + alibaba.new.product.add；token 刷新。</li>
 *   <li>✅ 订单归集 pullOrders（getSellerOrderList 增量拉单）+ 发货 pushShipment
 *       （OpDeliverySendOrder.offline 自联物流填单号），见 {@link Ali1688OrderClient}。</li>
 *   <li>🔧 改价/改库存/下架：属商品 API 范畴、可做，需 edit/modify 回读重提，暂 TODO(BIZ) 待实现。</li>
 * </ul>
 *
 * @author tserp
 */
@Slf4j
@Component
public class Alibaba1688Adapter implements ProductAdapter, StockAdapter, OrderAdapter,
        LogisticsAdapter, ChannelAuthAdapter {

    public static final String CHANNEL = "ALIBABA_1688";
    /** 已订购 新版商品管理 + 订单管理；无售后 API，故不声明 AFTER_SALE */
    private static final EnumSet<Capability> CAPS =
            EnumSet.of(Capability.PRODUCT, Capability.STOCK, Capability.ORDER, Capability.LOGISTICS);
    private static final String NS_PRODUCT = "com.alibaba.product";

    private final ChannelShopMapper shopMapper;
    private final AesCipher aesCipher;
    private final Ali1688Properties props;
    private final BookCatalogService catalogService;

    public Alibaba1688Adapter(ChannelShopMapper shopMapper, AesCipher aesCipher, Ali1688Properties props,
                              BookCatalogService catalogService) {
        this.shopMapper = shopMapper;
        this.aesCipher = aesCipher;
        this.props = props;
        this.catalogService = catalogService;
    }

    @Override
    public String channel() {
        return CHANNEL;
    }

    @Override
    public EnumSet<Capability> capabilities() {
        return CAPS;
    }

    /** 拼一个绑定了本店凭证的 AliClient（appSecret 解密）。 */
    private AliClient client(ChannelShop shop) {
        String secret = aesCipher.decrypt(shop.getAppSecretEnc());
        if (StrUtil.isBlank(shop.getAppKey()) || StrUtil.isBlank(secret)) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 店铺缺 appKey/appSecret，请先在渠道店铺页填写");
        }
        return new AliClient(shop.getAppKey(), secret, props.getRedirectUri(),
                props.getAuthBaseUrl(), props.getGatewayUrl(), props.getSite(), props.getTimeoutMs());
    }

    /** 取启用的 1688 店铺；无则报错。 */
    private ChannelShop enabledShop() {
        ChannelShop shop = shopMapper.selectOne(Wrappers.<ChannelShop>lambdaQuery()
                .eq(ChannelShop::getChannel, CHANNEL)
                .eq(ChannelShop::getEnabled, 1)
                .last("LIMIT 1"));
        if (shop == null) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 无启用店铺");
        }
        return shop;
    }

    private String accessToken(ChannelShop shop) {
        String token = aesCipher.decrypt(shop.getAccessTokenEnc());
        if (StrUtil.isBlank(token)) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 店铺未授权（无 access_token），请先完成 OAuth 授权");
        }
        return token;
    }

    // ── OAuth 授权 URL（供控制器生成跳转链接）──

    public String buildAuthorizeUrl(String state) {
        ChannelShop shop = enabledShop();
        return client(shop).buildAuthorizeUrl(state);
    }

    /** 用 code 换 token 并持久化（密文）。返回换到的过期时间。 */
    public LocalDateTime bindByCode(String code) {
        ChannelShop shop = enabledShop();
        AliClient.TokenResult t = client(shop).exchangeCode(code);
        persistToken(shop, t.accessToken(), t.refreshToken(), t.expireAt());
        return t.expireAt();
    }

    private void persistToken(ChannelShop shop, String accessToken, String refreshToken, LocalDateTime expireAt) {
        shop.setAccessTokenEnc(aesCipher.encrypt(accessToken));
        if (StrUtil.isNotBlank(refreshToken)) {
            shop.setRefreshTokenEnc(aesCipher.encrypt(refreshToken));
        }
        shop.setTokenExpireAt(expireAt);
        shopMapper.updateById(shop);
    }

    // ── 能力实现：Product / Stock / Order / Logistics / Auth ──

    @Override
    public PublishResult publish(PublishCommand command) {
        // 一键广播路径：按命令 + 全局默认配置组装 form，走统一 publishForm
        Long catId = props.getDefaultCategoryId();
        if (catId == null) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "1688 建品缺默认类目（tserp.channel.ali1688.default-category-id 未配置）");
        }
        Ali1688PublishForm form = new Ali1688PublishForm();
        form.setCategoryId(catId);
        form.setTitle(command.getTitle());
        form.setConditionGrade(command.getConditionGrade());
        form.setPrice(command.getPrice());
        form.setQty(command.getQty());
        form.setImages(command.getImages());
        form.setSendAddressId(props.getSendAddressId());
        form.setFreightTemplateId(props.getFreightTemplateId());
        return publishForm(form, command.getIsbn13());
    }

    /**
     * 按可编辑 form 建品（1688 发布编辑器路径）。catProp 优先用 form 里编辑器改过的值，为空则按书目自动映射。
     * 固定字段（报价/单位/起订量/货源/库存扣减/立即上架）由此写死；件重尺/发货地址等取 form（缺省回配置）。
     */
    public PublishResult publishForm(Ali1688PublishForm form, String isbn13) {
        ChannelShop shop = enabledShop();
        AliClient c = client(shop);
        String token = accessToken(shop);
        Long catId = form.getCategoryId() != null ? form.getCategoryId() : props.getDefaultCategoryId();
        if (catId == null) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 建品缺类目");
        }
        // 类目属性 + 候选（候选供 CHK_BASIC_ONEOF 回退重试）
        BookCatalog book = catalogService.matchByIsbn(isbn13).orElse(null);
        Ali1688Schema.CategorySchema schema = fetchSchema(c, token, catId, "cbu");
        Map<String, Object> catProp;
        Map<String, List<Ali1688Schema.AttrOption>> candidates;
        if (form.getCatProp() != null && !form.getCatProp().isEmpty()) {
            catProp = form.getCatProp();
            candidates = book != null ? BookCatPropMapper.build(schema, book, form.getConditionGrade()).candidates()
                    : new LinkedHashMap<>();
        } else if (book != null) {
            BookCatPropMapper.Result mapped = BookCatPropMapper.build(schema, book, form.getConditionGrade());
            catProp = mapped.catProp();
            candidates = mapped.candidates();
        } else {
            catProp = new LinkedHashMap<>();
            candidates = new LinkedHashMap<>();
        }
        // 图片银行
        List<String> ibankUrls = uploadImages(c, token, form.getImages());
        if (ibankUrls.isEmpty()) {
            return PublishResult.builder().success(false).failReason("1688 建品失败：无可上传的商品主图").build();
        }
        Map<String, Object> formValues = buildFormValues(form, catProp, ibankUrls);
        return addWithRetry(c, token, catId, formValues, candidates, isbn13);
    }

    /** 编辑器预填用：拉 schema + 按书目自动映射 catProp（含候选，供编辑器渲染选项）。 */
    public BookCatPropMapper.Result resolveCatProp(long catId, String isbn13, String grade) {
        ChannelShop shop = enabledShop();
        AliClient c = client(shop);
        String token = accessToken(shop);
        BookCatalog book = catalogService.matchByIsbn(isbn13).orElse(null);
        Ali1688Schema.CategorySchema schema = fetchSchema(c, token, catId, "cbu");
        return book != null ? BookCatPropMapper.build(schema, book, grade)
                : new BookCatPropMapper.Result(new LinkedHashMap<>(), new LinkedHashMap<>());
    }

    /** 下载我方图 → 传图片银行换 ibank 地址（≤5 张）。 */
    private List<String> uploadImages(AliClient c, String token, List<String> images) {
        long albumId = props.getAlbumId() != null ? props.getAlbumId()
                : c.createAlbum(token, "拾贝图书ERP素材");
        List<String> out = new ArrayList<>();
        for (String url : images == null ? List.<String>of() : images) {
            if (out.size() >= 5) {
                break;
            }
            try {
                byte[] bytes = HttpUtil.downloadBytes(url);
                if (bytes == null || bytes.length == 0) {
                    continue;
                }
                // TODO(BIZ): 图片银行只收 JPG/PNG，WebP 会 errorCode 32；如源图非 JPG/PNG，联调时加转码。
                String name = "book-" + Math.abs(url.hashCode()) + ".jpg";
                out.add(c.uploadPhoto(token, name, Base64.getEncoder().encodeToString(bytes), albumId));
            } catch (Exception e) {
                log.warn("[1688] 图上传失败，跳过 {}：{}", url, e.getMessage());
            }
        }
        return out;
    }

    /** 组装建品 formValues：form 显式值 + 二手书固定字段 + catProp。 */
    private Map<String, Object> buildFormValues(Ali1688PublishForm form, Map<String, Object> catProp, List<String> ibankUrls) {
        Map<String, Object> fv = new LinkedHashMap<>();
        fv.put("title", clampTitle(form.getTitle()));
        fv.put("primaryPicture", Map.of("imageList", ibankUrls.stream().map(u -> Map.of("url", u)).toList()));
        fv.put("description", Map.of("detailList", List.of(Map.of(
                "id", "0", "title", "图文详情",
                "content", buildDescriptionHtml(form.getTitle(), form.getConditionGrade(), ibankUrls),
                "isRequired", true))));
        // 固定字段（二手书）
        fv.put("quotationType", Map.of("value", 2)); // 按数量报价
        fv.put("priceRange", List.of(Map.of("pricerange_beginAmount", 1,
                "pricerange_price", form.getPrice() != null ? form.getPrice() : BigDecimal.ZERO)));
        fv.put("beginAmount", props.getDefaultMoq());
        fv.put("cbuUnit", Map.of("unit", props.getUnit()));
        fv.put("upshelfTime", Map.of("value", 1));
        fv.put("onlineTrade", Map.of("value", 17410));
        fv.put("invReduce", Map.of("value", "1"));
        fv.put("supplyType", List.of(1));
        if (form.getQty() != null && form.getQty() > 0) {
            fv.put("totalSales", form.getQty());
        }
        if (form.getSendAddressId() != null) {
            fv.put("cbuSendAddress", Map.of("value", form.getSendAddressId()));
        }
        fv.put("freight", form.getFreightTemplateId() != null
                ? Map.of("freightType", "T", "freightId", form.getFreightTemplateId(), "isNeedWeight", false)
                : Map.of("freightType", "C"));
        if (form.getDeliveryTime() != null) {
            fv.put("deliveryTime", Map.of("value", form.getDeliveryTime()));
        }
        // 件重尺（form 优先，缺省回配置）
        int wg = form.getWeightG() != null ? form.getWeightG() : props.getDefaultWeightG();
        int l = form.getLengthCm() != null ? form.getLengthCm() : props.getDefaultLengthCm();
        int w = form.getWidthCm() != null ? form.getWidthCm() : props.getDefaultWidthCm();
        int h = form.getHeightCm() != null ? form.getHeightCm() : props.getDefaultHeightCm();
        Map<String, Object> dimsFull = new LinkedHashMap<>();
        dimsFull.put("length", l);
        dimsFull.put("width", w);
        dimsFull.put("height", h);
        dimsFull.put("weight", wg);
        dimsFull.put("volume", l * w * h);
        fv.put("officialLogistics", Map.of("showLogisticsCategory", "offer", "offerInfo", dimsFull));
        if (catProp != null && !catProp.isEmpty()) {
            fv.put("catProp", new LinkedHashMap<>(catProp));
        }
        return fv;
    }

    /** 提交建品 add，catProp 被拒（CHK_BASIC_ONEOF）按候选回退重试（≤6 次）；解析 offerId。 */
    private PublishResult addWithRetry(AliClient c, String token, long catId, Map<String, Object> formValues,
                                       Map<String, List<Ali1688Schema.AttrOption>> candidates, String isbn13) {
        Map<String, Object> systemParam = Map.of("catId", catId, "contextPath", "/popular");
        JSONObject result = null;
        Map<String, Integer> catIdx = new LinkedHashMap<>();
        for (int attempt = 0; attempt < 6; attempt++) {
            Map<String, Object> dataBody = Map.of(
                    "global", Map.of("systemParam", systemParam), "formValues", formValues);
            Map<String, String> params = new LinkedHashMap<>();
            params.put("catId", String.valueOf(catId));
            params.put("scene", "cbu");
            params.put("dataBody", JSONUtil.toJsonStr(dataBody));
            JSONObject resp = c.call(NS_PRODUCT, "alibaba.new.product.add", token, params);
            result = resp.getJSONObject("result");
            if (result != null && result.getBool("success", false)) {
                break;
            }
            if (!advanceRejected(result, formValues, candidates, catIdx)) {
                break;
            }
        }
        if (result == null || !result.getBool("success", false)) {
            String msg = result == null ? "无 result"
                    : result.getStr("bizMsg", result.getStr("errorMessage",
                    result.getStr("bizCode", result.getStr("errorCode", "未知错误"))));
            return PublishResult.builder().success(false).failReason("1688 建品失败：" + msg).build();
        }
        Object bizRaw = result.get("bizData");
        String bizStr = bizRaw instanceof JSONObject bo ? bo.getStr("dataJson", "{}") : String.valueOf(bizRaw);
        JSONObject data = JSONUtil.parseObj(StrUtil.isBlank(bizStr) ? "{}" : bizStr);
        Long offerId = data.getLong("itemId", data.getLong("offerId", null));
        if (offerId == null) {
            return PublishResult.builder().success(false).failReason("1688 建品返回无 itemId/offerId").build();
        }
        log.info("[1688] 建品成功 offerId={} isbn={}", offerId, isbn13);
        return PublishResult.builder().success(true).channelItemId(String.valueOf(offerId)).build();
    }

    // 改价/改库存/下架属**商品 API 范畴**（当前授权可覆盖），但需 alibaba.new.product.edit 回读原商品重提表单，
    // 尚未实现；标 TODO(BIZ) 待做（非权限阻塞，与订单不同）。

    @Override
    public void updatePrice(String channelItemId, BigDecimal price) {
        // TODO(BIZ): 1688 改价需 alibaba.new.product.edit 重提表单（回读原商品 + 改 priceRange），待实现。
        log.warn("[1688] updatePrice 尚未实现 offerId={} price={}", channelItemId, price);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 改价尚未实现（商品 API 可做，待接入）");
    }

    @Override
    public void updateStock(String channelItemId, int qty) {
        // TODO(BIZ): 防超卖联动改可售数——alibaba.new.product.edit 改 totalSales，待实现。
        log.warn("[1688] updateStock 尚未实现 offerId={} qty={}", channelItemId, qty);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 改库存尚未实现（商品 API 可做，待接入）");
    }

    @Override
    public void offShelf(String channelItemId) {
        // TODO(BIZ): 售罄下架——alibaba.product.offlineToWindow（下架到仓库，非 delete 硬删），待实现。
        log.warn("[1688] offShelf 尚未实现 offerId={}", channelItemId);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 下架尚未实现（商品 API 可做，待接入）");
    }

    // 订单/物流：订单管理解决方案（商家版）已订购 → getSellerOrderList 拉单、OpDeliverySendOrder.offline 发货。

    @Override
    public List<ChannelOrderDTO> pullOrders(LocalDateTime since) {
        ChannelShop shop = enabledShop();
        AliClient c = client(shop);
        String token = accessToken(shop);
        List<ChannelOrderDTO> out = new ArrayList<>();
        // 增量拉单（modifyStart=since）；≤20/页，翻页至取空或满 20 页（防跑飞）
        for (int page = 1; page <= 20; page++) {
            List<Ali1688OrderClient.ParsedOrder> orders =
                    Ali1688OrderClient.listSellerOrders(c, token, since, null, page, 20);
            if (orders.isEmpty()) {
                break;
            }
            // 一订单多明细 → 每个明细一条 ChannelOrderDTO（按 channelItemId=productID 归到 listing 扣减）
            for (Ali1688OrderClient.ParsedOrder o : orders) {
                for (Ali1688OrderClient.OrderItem it : o.items()) {
                    out.add(ChannelOrderDTO.builder()
                            .channelOrderNo(o.orderId())
                            .channelItemId(it.productId())
                            .qty(it.quantity())
                            .price(it.price())
                            .buyerNick(o.buyerLoginId())
                            .paidAt(o.createTime())
                            .build());
                }
            }
            if (orders.size() < 20) {
                break;
            }
        }
        log.info("[1688] pullOrders since={} 拉到 {} 条明细", since, out.size());
        return out;
    }

    /**
     * 联调诊断：发一本测试书（会在店铺产生**公开商品**）。设定类目/发货地址(持久化到配置)，
     * 书名前加【测试】，取书目 cover 作图。返回 PublishResult（含 offerId / 失败原因）。
     */
    public PublishResult publishTest(String isbn13, BigDecimal price, long catId, Long sendAddressId, String imageUrl) {
        props.setDefaultCategoryId(catId);
        if (sendAddressId != null) {
            props.setSendAddressId(sendAddressId);
        }
        BookCatalog book = catalogService.matchByIsbn(isbn13).orElse(null);
        String title = book != null && StrUtil.isNotBlank(book.getTitle()) ? book.getTitle() : isbn13;
        List<String> images = new ArrayList<>();
        if (StrUtil.isNotBlank(imageUrl)) {
            images.add(imageUrl);
        } else if (book != null && StrUtil.isNotBlank(book.getCoverUrl())) {
            images.add(book.getCoverUrl());
        }
        return publish(PublishCommand.builder()
                .isbn13(isbn13).title("【测试】" + title).conditionGrade("P9")
                .price(price).qty(1).images(images).build());
    }

    /** 只读诊断：物流公司列表（companyName→companyNo）。验证发货接口鉴权，无副作用。 */
    public Map<String, String> logisticsCompaniesForTest() {
        ChannelShop shop = enabledShop();
        return Ali1688OrderClient.logisticsCompanies(client(shop), accessToken(shop));
    }

    @Override
    public void pushShipment(String channelOrderNo, String carrier, String trackingNo) {
        ChannelShop shop = enabledShop();
        AliClient c = client(shop);
        String token = accessToken(shop);
        // carrier(承运商名) → cpCode(物流公司 companyNo)：物流公司列表模糊匹配，匹配不到则直接把 carrier 当 cpCode
        Map<String, String> companies = Ali1688OrderClient.logisticsCompanies(c, token);
        String cpCode = null;
        String name = carrier;
        for (Map.Entry<String, String> e : companies.entrySet()) {
            if (e.getKey().contains(carrier) || carrier.contains(e.getKey())) {
                cpCode = e.getValue();
                name = e.getKey();
                break;
            }
        }
        if (cpCode == null) {
            cpCode = carrier;
        }
        Ali1688OrderClient.sendGoodsOffline(c, token, channelOrderNo, cpCode, name, trackingNo);
        log.info("[1688] 发货 order={} cp={} mail={}", channelOrderNo, cpCode, trackingNo);
    }

    @Override
    public LocalDateTime refreshToken(Long shopId) {
        ChannelShop shop = shopMapper.selectById(shopId);
        if (shop == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "店铺不存在");
        }
        String refresh = aesCipher.decrypt(shop.getRefreshTokenEnc());
        if (StrUtil.isBlank(refresh)) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 店铺无 refresh_token，需重新授权");
        }
        AliClient.TokenResult t = client(shop).refreshToken(refresh);
        persistToken(shop, t.accessToken(), t.refreshToken(), t.expireAt());
        return t.expireAt();
    }

    // ── 类目发现（管理端：搜叶子类目 + 导出属性 schema）──

    /** 按关键字搜叶子类目（供选类目 ID）。 */
    public List<Map<String, Object>> searchCategories(String keyword) {
        ChannelShop shop = enabledShop();
        JSONObject resp = client(shop).call(NS_PRODUCT, "alibaba.category.searchByKeyword",
                accessToken(shop), Map.of("keyword", keyword));
        JSONArray products = resp.getJSONArray("products");
        List<Map<String, Object>> out = new ArrayList<>();
        if (products != null) {
            for (Object o : products) {
                if (o instanceof JSONObject cat && cat.getLong("categoryID") != null) {
                    out.add(Map.of("categoryId", cat.getLong("categoryID"),
                            "name", cat.getStr("name", ""), "isLeaf", cat.getBool("isLeaf", false)));
                }
            }
        }
        return out;
    }

    /** 导出某叶子类目全部属性（name/label/是否必填/是否可自定义/候选值），供确认类目与配 default-category-id。 */
    public Map<String, Object> dumpCategorySchema(long catId) {
        ChannelShop shop = enabledShop();
        Ali1688Schema.CategorySchema s = fetchSchema(client(shop), accessToken(shop), catId, "cbu");
        List<Map<String, Object>> propList = s.catProps().stream().map(p -> {
            Map<String, Object> m = new LinkedHashMap<>();
            m.put("name", p.name());
            m.put("label", p.label());
            m.put("required", p.required());
            m.put("customizable", p.customizable());
            m.put("options", p.options().stream().limit(30)
                    .map(o -> Map.of("value", o.value(), "text", o.text() == null ? "" : o.text())).toList());
            return m;
        }).toList();
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("catId", catId);
        out.put("requiredFieldIds", s.requiredFieldIds());
        out.put("requiredCatPropCount", s.requiredCatProps().size());
        out.put("sendAddresses", s.sendAddresses().stream()
                .map(a -> Map.of("value", a.value(), "text", a.text() == null ? "" : a.text())).toList());
        out.put("catProps", propList);
        return out;
    }

    /** 拉并解析类目发布规则（getSchema）。 */
    private Ali1688Schema.CategorySchema fetchSchema(AliClient c, String token, long catId, String scene) {
        JSONObject resp = c.call(NS_PRODUCT, "alibaba.new.product.getSchema", token,
                Map.of("catId", String.valueOf(catId), "scene", scene));
        JSONObject result = resp.getJSONObject("result");
        if (result == null || !result.getBool("success", false) || result.get("bizData") == null) {
            String reason = result == null ? "无 result"
                    : result.getStr("bizMsg", result.getStr("errorMessage",
                    result.getStr("bizCode", "无 bizData")));
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "1688 getSchema 失败(catId " + catId + ")：" + reason.replaceAll("<[^>]+>", ""));
        }
        Object biz = result.get("bizData");
        String bizStr = biz instanceof JSONObject bo ? bo.getStr("dataJson") : String.valueOf(biz);
        return Ali1688Schema.parse(catId, JSONUtil.parseObj(StrUtil.isBlank(bizStr) ? "{}" : bizStr));
    }

    /** 被拒的 catProp（CHK_BASIC_ONEOF）换下一个候选；有推进返回 true。 */
    @SuppressWarnings("unchecked")
    private static boolean advanceRejected(JSONObject result, Map<String, Object> formValues,
                                           Map<String, List<Ali1688Schema.AttrOption>> candidates,
                                           Map<String, Integer> catIdx) {
        if (result == null || !(formValues.get("catProp") instanceof Map)) {
            return false;
        }
        Map<String, Object> catProp = (Map<String, Object>) formValues.get("catProp");
        boolean advanced = false;
        for (String name : parseRejectedCatProps(result)) {
            List<Ali1688Schema.AttrOption> opts = candidates.get(name);
            int next = catIdx.getOrDefault(name, 0) + 1;
            if (opts != null && next < opts.size()) {
                catIdx.put(name, next);
                Ali1688Schema.AttrOption o = opts.get(next);
                Map<String, Object> v = new LinkedHashMap<>();
                v.put("value", o.value());
                if (o.text() != null) {
                    v.put("text", o.text());
                }
                catProp.put(name, v);
                advanced = true;
            }
        }
        return advanced;
    }

    /** 从 add 失败响应里解析出「值不在范围(CHK_BASIC_ONEOF)」的 catProp 属性名。 */
    private static List<String> parseRejectedCatProps(JSONObject result) {
        List<String> out = new ArrayList<>();
        try {
            Object biz = result.get("bizData");
            String str = biz instanceof JSONObject bo ? bo.getStr("dataJson") : (biz == null ? null : String.valueOf(biz));
            if (StrUtil.isBlank(str)) {
                return out;
            }
            JSONObject node = JSONUtil.parseObj(str);
            for (String k : new String[]{"data", "models", "formError", "catProp"}) {
                node = node == null ? null : node.getJSONObject(k);
            }
            JSONObject itemMessage = node == null ? null : node.getJSONObject("itemMessage");
            if (itemMessage == null) {
                return out;
            }
            for (String name : itemMessage.keySet()) {
                JSONObject v = itemMessage.getJSONObject(name);
                JSONArray msgs = v == null ? null : v.getJSONArray("message");
                if (msgs == null) {
                    continue;
                }
                for (Object m : msgs) {
                    if (m instanceof JSONObject mo && "CHK_BASIC_ONEOF".equals(mo.getStr("code"))) {
                        out.add(name);
                        break;
                    }
                }
            }
        } catch (Exception ignore) {
            // 解析失败即无候选可回退
        }
        return out;
    }

    /** 1688 标题上限：60 个半角单位（汉字记 2）。超长截断。 */
    private static String clampTitle(String title) {
        String t = title == null ? "" : title.trim();
        int units = 0;
        StringBuilder out = new StringBuilder();
        for (int i = 0; i < t.length(); i++) {
            char ch = t.charAt(i);
            int w = ch > 127 ? 2 : 1;
            if (units + w > 60) {
                break;
            }
            units += w;
            out.append(ch);
        }
        return out.toString();
    }

    /** 图文详情 HTML：只放 ibank 图（详情 HTML 不收外链/data URL）。 */
    private static String buildDescriptionHtml(String title, String conditionGrade, List<String> ibankUrls) {
        StringBuilder sb = new StringBuilder();
        sb.append("<p>").append(esc(title)).append("</p>");
        if (StrUtil.isNotBlank(conditionGrade)) {
            sb.append("<p>品相：").append(esc(conditionGrade)).append("</p>");
        }
        for (String u : ibankUrls) {
            String abs = u.startsWith("http") ? u : "https://cbu01.alicdn.com/" + u;
            sb.append("<p><img src=\"").append(abs).append("\"></p>");
        }
        return sb.toString();
    }

    private static String esc(String s) {
        return s == null ? "" : s.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
