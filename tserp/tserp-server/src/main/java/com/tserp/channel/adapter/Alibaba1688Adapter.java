package com.tserp.channel.adapter;

import cn.hutool.core.util.StrUtil;
import cn.hutool.http.HttpUtil;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.tserp.channel.adapter.ali.AliClient;
import com.tserp.channel.adapter.ali.Ali1688Properties;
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
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 1688（阿里巴巴）渠道适配器。基于 {@link AliClient}（HMAC-SHA1 签名 + OAuth + 网关）。
 *
 * <p>凭证：从 channel_shop（channel='ALIBABA_1688', enabled=1）取 appKey/appSecret/accessToken，
 * appSecret/token AES 密文，调用前解密。
 *
 * <p>已联通（有 ec-kevinai 生产参照）：建品 publish（图片银行 + alibaba.new.product.add）、
 * token 刷新。防超卖相关的改价/改库存/下架与订单归集需 1688 交易/商品 API 联调校准，暂标 TODO(BIZ)。
 *
 * @author tserp
 */
@Slf4j
@Component
public class Alibaba1688Adapter implements ChannelAdapter {

    public static final String CHANNEL = "ALIBABA_1688";
    private static final String NS_PRODUCT = "com.alibaba.product";

    private final ChannelShopMapper shopMapper;
    private final AesCipher aesCipher;
    private final Ali1688Properties props;

    public Alibaba1688Adapter(ChannelShopMapper shopMapper, AesCipher aesCipher, Ali1688Properties props) {
        this.shopMapper = shopMapper;
        this.aesCipher = aesCipher;
        this.props = props;
    }

    @Override
    public String channel() {
        return CHANNEL;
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

    // ── ChannelAdapter ──

    @Override
    public PublishResult publish(PublishCommand command) {
        ChannelShop shop = enabledShop();
        AliClient c = client(shop);
        String token = accessToken(shop);
        Long catId = props.getDefaultCategoryId();
        if (catId == null) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "1688 建品缺默认类目（tserp.channel.ali1688.default-category-id 未配置）");
        }

        // 1) 图片银行：外部图 URL 1688 不收，须先传换 img/ibank 地址
        long albumId = props.getAlbumId() != null ? props.getAlbumId()
                : c.createAlbum(token, "拾贝图书ERP素材");
        List<String> ibankUrls = new ArrayList<>();
        for (String url : command.getImages() == null ? List.<String>of() : command.getImages()) {
            if (ibankUrls.size() >= 5) {
                break;
            }
            try {
                byte[] bytes = HttpUtil.downloadBytes(url);
                if (bytes == null || bytes.length == 0) {
                    continue;
                }
                // TODO(BIZ): 图片银行只收 JPG/PNG，WebP 会 errorCode 32；如源图非 JPG/PNG，联调时加转码。
                String name = "book-" + Math.abs(url.hashCode()) + ".jpg";
                ibankUrls.add(c.uploadPhoto(token, name, Base64.getEncoder().encodeToString(bytes), albumId));
            } catch (Exception e) {
                log.warn("[1688] 图上传失败，跳过 {}：{}", url, e.getMessage());
            }
        }
        if (ibankUrls.isEmpty()) {
            return PublishResult.builder().success(false)
                    .failReason("1688 建品失败：无可上传的商品主图").build();
        }

        // 2) 发布表单（二手书：单一固定价 → 单档阶梯价，MOQ 默认 1）
        Map<String, Object> formValues = new LinkedHashMap<>();
        formValues.put("title", clampTitle(command.getTitle()));
        formValues.put("primaryPicture", Map.of("imageList", ibankUrls.stream()
                .map(u -> Map.of("url", u)).toList()));
        formValues.put("description", Map.of("detailList", List.of(Map.of(
                "id", "0", "title", "图文详情", "content", buildDescriptionHtml(command, ibankUrls),
                "isRequired", true))));
        formValues.put("quotationType", Map.of("value", 2)); // 按数量报价（阶梯价）
        formValues.put("priceRange", List.of(Map.of(
                "pricerange_beginAmount", 1,
                "pricerange_price", command.getPrice() != null ? command.getPrice() : BigDecimal.ZERO)));
        formValues.put("beginAmount", props.getDefaultMoq());
        formValues.put("cbuUnit", Map.of("unit", props.getUnit()));
        formValues.put("upshelfTime", Map.of("value", 1));      // 立即上架
        formValues.put("onlineTrade", Map.of("value", 17410));  // 支持网上订购
        formValues.put("invReduce", Map.of("value", "1"));      // 下单扣减库存
        formValues.put("supplyType", List.of(1));               // 现货
        if (command.getQty() > 0) {
            formValues.put("totalSales", command.getQty());     // 可售总量
        }
        if (props.getSendAddressId() != null) {
            formValues.put("cbuSendAddress", Map.of("value", props.getSendAddressId()));
        }
        formValues.put("freight", props.getFreightTemplateId() != null
                ? Map.of("freightType", "T", "freightId", props.getFreightTemplateId(), "isNeedWeight", false)
                : Map.of("freightType", "C"));
        // TODO(BIZ): 类目必填属性 catProp 因叶子类目而异（书号/出版社等），需 getSchema 解析后按 SKU 注入；
        //            当前不写死，联调时补全，否则部分类目会 CHK_BASIC_ONEOF。

        Map<String, Object> dataBody = Map.of(
                "global", Map.of("systemParam", Map.of("catId", catId, "contextPath", "/popular")),
                "formValues", formValues);
        Map<String, String> params = new LinkedHashMap<>();
        params.put("catId", String.valueOf(catId));
        params.put("scene", "cbu");
        params.put("dataBody", JSONUtil.toJsonStr(dataBody));

        JSONObject resp = c.call(NS_PRODUCT, "alibaba.new.product.add", token, params);
        JSONObject result = resp.getJSONObject("result");
        if (result == null || !result.getBool("success", false)) {
            String msg = result == null ? "无 result"
                    : result.getStr("bizMsg", result.getStr("errorMessage",
                    result.getStr("bizCode", result.getStr("errorCode", "未知错误"))));
            return PublishResult.builder().success(false).failReason("1688 建品失败：" + msg).build();
        }
        // bizData 可能是 JSON 串或 { dataJson }
        Object bizRaw = result.get("bizData");
        String bizStr = bizRaw instanceof JSONObject bo ? bo.getStr("dataJson", "{}") : String.valueOf(bizRaw);
        JSONObject data = JSONUtil.parseObj(StrUtil.isBlank(bizStr) ? "{}" : bizStr);
        Long offerId = data.getLong("itemId", data.getLong("offerId", null));
        if (offerId == null) {
            return PublishResult.builder().success(false).failReason("1688 建品返回无 itemId/offerId").build();
        }
        log.info("[1688] 建品成功 offerId={} isbn={}", offerId, command.getIsbn13());
        return PublishResult.builder().success(true).channelItemId(String.valueOf(offerId)).build();
    }

    @Override
    public void updatePrice(String channelItemId, BigDecimal price) {
        // TODO(BIZ): 1688 改价需 alibaba.new.product.edit 重提表单（需回读原商品）或专用改价 API，联调校准。
        log.warn("[1688] updatePrice 待联调接入 offerId={} price={}", channelItemId, price);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 改价待联调接入");
    }

    @Override
    public void updateStock(String channelItemId, int qty) {
        // TODO(BIZ): 防超卖联动改可售数——需确认 1688 库存更新 API（amountOnSale / edit totalSales），联调校准。
        log.warn("[1688] updateStock 待联调接入 offerId={} qty={}", channelItemId, qty);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 改库存待联调接入");
    }

    @Override
    public void offShelf(String channelItemId) {
        // TODO(BIZ): 售罄下架——需确认 1688 下架 API（alibaba.product.offlineToWindow，非 delete 硬删），联调校准。
        log.warn("[1688] offShelf 待联调接入 offerId={}", channelItemId);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 下架待联调接入");
    }

    @Override
    public List<ChannelOrderDTO> pullOrders(LocalDateTime since) {
        // TODO(BIZ): 订单归集——需接 1688 交易 API（alibaba.trade.getSellerOrderList 等），联调校准。
        log.warn("[1688] pullOrders 待联调接入 since={}", since);
        return List.of();
    }

    @Override
    public void pushShipment(String channelOrderNo, String carrier, String trackingNo) {
        // TODO(BIZ): 发货回传——需接 1688 物流 API，联调校准。
        log.warn("[1688] pushShipment 待联调接入 orderNo={} carrier={} tracking={}", channelOrderNo, carrier, trackingNo);
        throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 发货回传待联调接入");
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
    private static String buildDescriptionHtml(PublishCommand cmd, List<String> ibankUrls) {
        StringBuilder sb = new StringBuilder();
        sb.append("<p>").append(esc(cmd.getTitle())).append("</p>");
        if (StrUtil.isNotBlank(cmd.getConditionGrade())) {
            sb.append("<p>品相：").append(esc(cmd.getConditionGrade())).append("</p>");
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
