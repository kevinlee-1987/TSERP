package com.tserp.channel.adapter.ali;

import cn.hutool.core.util.StrUtil;
import cn.hutool.json.JSONArray;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * 1688 订单/物流（卖家视角）。移植自 ec-kevinai/src/adapters/publish/1688-order.ts（已按开放平台文档核对）。
 * 权限：订单管理解决方案（商家版）。
 *
 * <ul>
 *   <li>订单列表 com.alibaba.trade / alibaba.trade.getSellerOrderList（增量 modifyStartTime + 明文买家信息）</li>
 *   <li>发货     com.alibaba.logistics / alibaba.logistics.OpDeliverySendOrder.offline（自联物流填单号）</li>
 *   <li>物流公司 com.alibaba.logistics / alibaba.logistics.OpQueryLogisticCompanyList.offline（companyNo=发货 cpCode）</li>
 * </ul>
 *
 * @author tserp
 */
public final class Ali1688OrderClient {

    private static final String TRADE_NS = "com.alibaba.trade";
    private static final String LOGISTICS_NS = "com.alibaba.logistics";
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("yyyyMMddHHmmssSSS");
    private static final Pattern DATE = Pattern.compile("^(\\d{4})(\\d{2})(\\d{2})(\\d{2})(\\d{2})(\\d{2})");

    private Ali1688OrderClient() {
    }

    /** 订单明细行。 */
    public record OrderItem(String productId, String skuId, String name, int quantity, BigDecimal price) {
    }

    /** 归一化订单（卖家视角）。 */
    public record ParsedOrder(String orderId, String status, BigDecimal totalAmount, String buyerLoginId,
                              LocalDateTime createTime, boolean canSend, List<OrderItem> items) {
    }

    /**
     * 拉卖家订单列表（增量：modifyStart=上次同步时间）。1688 ≤20/页。
     * needBuyerAddressAndPhone=true（商家自用授权直接返回明文买家信息）；needCheckSend=true 才有可发货标记。
     */
    public static List<ParsedOrder> listSellerOrders(AliClient c, String token, LocalDateTime modifyStart,
                                                     String orderStatus, int page, int pageSize) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("page", String.valueOf(page));
        p.put("pageSize", String.valueOf(Math.min(pageSize, 20)));
        p.put("needBuyerAddressAndPhone", "true");
        p.put("needCheckSend", "true");
        if (StrUtil.isNotBlank(orderStatus)) {
            p.put("orderStatus", orderStatus);
        }
        if (modifyStart != null) {
            p.put("modifyStartTime", fmt1688(modifyStart));
        }
        JSONObject resp = c.call(TRADE_NS, "alibaba.trade.getSellerOrderList", token, p);
        ensureOk(resp, "getSellerOrderList");
        List<ParsedOrder> out = new ArrayList<>();
        JSONArray result = resp.getJSONArray("result");
        if (result != null) {
            for (Object o : result) {
                if (o instanceof JSONObject t) {
                    ParsedOrder po = parseOrder(t);
                    if (po != null) {
                        out.add(po);
                    }
                }
            }
        }
        return out;
    }

    private static ParsedOrder parseOrder(JSONObject t) {
        JSONObject base = t.getJSONObject("baseInfo");
        if (base == null) {
            return null;
        }
        // ⚠️ 订单号优先 idOfStr（1688 订单号 19 位，数字解析会丢精度）
        String orderId = base.getStr("idOfStr", base.getStr("id"));
        if (StrUtil.isBlank(orderId)) {
            return null;
        }
        String status = base.getStr("status", "unknown");
        List<OrderItem> items = new ArrayList<>();
        JSONArray pis = t.getJSONArray("productItems");
        if (pis != null) {
            for (Object x : pis) {
                if (x instanceof JSONObject it) {
                    items.add(new OrderItem(
                            it.getStr("productID"), it.getStr("skuID"), it.getStr("name"),
                            it.getInt("quantity", 0), it.getBigDecimal("price", BigDecimal.ZERO)));
                }
            }
        }
        return new ParsedOrder(orderId, status,
                base.getBigDecimal("totalAmount", BigDecimal.ZERO),
                base.getStr("buyerLoginId"),
                parse1688Date(base.getStr("createTime")),
                "waitsellersend".equals(status), items);
    }

    /** 自联物流发货（填单号）。cpCode=物流公司 companyNo（非数字 id）。 */
    public static void sendGoodsOffline(AliClient c, String token, String orderId,
                                        String cpCode, String companyName, String mailNo) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("sendGoods", JSONUtil.toJsonStr(List.of(Map.of("sourceId", orderId))));
        p.put("extBody", JSONUtil.toJsonStr(Map.of(
                "cpCode", cpCode, "logisticsCpName", companyName, "mailNo", mailNo)));
        JSONObject resp = c.call(LOGISTICS_NS, "alibaba.logistics.OpDeliverySendOrder.offline", token, p);
        ensureOk(resp, "OpDeliverySendOrder.offline");
    }

    /** 自联物流的物流公司列表：companyName → companyNo（发货 cpCode）。 */
    public static Map<String, String> logisticsCompanies(AliClient c, String token) {
        JSONObject resp = c.call(LOGISTICS_NS, "alibaba.logistics.OpQueryLogisticCompanyList.offline", token, Map.of());
        ensureOk(resp, "OpQueryLogisticCompanyList.offline");
        Map<String, String> m = new LinkedHashMap<>();
        JSONArray r = resp.getJSONArray("result");
        if (r != null) {
            for (Object o : r) {
                if (o instanceof JSONObject c2) {
                    String no = c2.getStr("companyNo");
                    String name = c2.getStr("companyName");
                    if (StrUtil.isNotBlank(no) && StrUtil.isNotBlank(name)) {
                        m.put(name, no);
                    }
                }
            }
        }
        return m;
    }

    private static void ensureOk(JSONObject r, String api) {
        Object s = r.get("success");
        boolean ok = Boolean.TRUE.equals(s) || "true".equals(String.valueOf(s));
        if (!ok) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "1688 " + api + " 失败：" + r.getStr("errorMessage", r.getStr("errorCode", "未知错误")));
        }
    }

    /** JS Date → 1688 时间串 yyyyMMddHHmmssSSS+0800（东八区）。入参本身按东八区处理。 */
    static String fmt1688(LocalDateTime d) {
        return d.format(FMT) + "+0800";
    }

    /** 1688 时间串 20180721172608000+0800 → LocalDateTime（取到秒）。 */
    static LocalDateTime parse1688Date(String s) {
        if (s == null) {
            return null;
        }
        Matcher m = DATE.matcher(s);
        if (!m.find()) {
            return null;
        }
        try {
            return LocalDateTime.of(Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2)),
                    Integer.parseInt(m.group(3)), Integer.parseInt(m.group(4)),
                    Integer.parseInt(m.group(5)), Integer.parseInt(m.group(6)));
        } catch (Exception e) {
            return null;
        }
    }
}
