package com.tserp.channel.controller;

import com.tserp.channel.adapter.Alibaba1688Adapter;
import com.tserp.common.result.Result;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 1688 OAuth 授权：管理端取授权跳转 URL（authed），1688 授权后浏览器回跳 callback（免登录，
 * 走 SaToken 放行的 /api/open/callback/**）→ code 换 token 落库。
 *
 * @author tserp
 */
@Slf4j
@Tag(name = "1688-OAuth 授权")
@RestController
@RequiredArgsConstructor
public class Ali1688OAuthController {

    private final Alibaba1688Adapter adapter;
    private final com.tserp.channel.service.Ali1688PublishService publishService;

    @Operation(summary = "发布编辑器预填", description = "按书目+模式预填全部 1688 字段(form)+类目 schema 元数据(schema)，供编辑器渲染")
    @GetMapping("/api/admin/system/shop/ali1688/publish-form")
    public Result<Map<String, Object>> publishForm(
            @RequestParam String isbn13,
            @RequestParam String mode,
            @RequestParam(required = false) String grade,
            @RequestParam(required = false) Long bookItemId,
            @RequestParam(required = false) Long catId) {
        com.tserp.channel.adapter.ali.Ali1688PublishForm form =
                publishService.resolveForm(isbn13, mode, grade, bookItemId, catId);
        Object schema = form.getCategoryId() != null ? publishService.schema(form.getCategoryId()) : Map.of();
        Map<String, Object> out = new java.util.LinkedHashMap<>();
        out.put("form", form);
        out.put("schema", schema);
        return Result.ok(out);
    }

    @Operation(summary = "发布到1688", description = "编辑器提交：记住类目/字段→建品→建 Listing。body: isbn13/mode/grade/bookItemId/form")
    @PostMapping("/api/admin/system/shop/ali1688/publish")
    public Result<com.tserp.channel.adapter.PublishResult> publish(@RequestBody Map<String, Object> body) {
        String isbn13 = String.valueOf(body.get("isbn13"));
        String mode = String.valueOf(body.get("mode"));
        String grade = body.get("grade") == null ? null : String.valueOf(body.get("grade"));
        Long bookItemId = body.get("bookItemId") == null ? null : Long.valueOf(String.valueOf(body.get("bookItemId")));
        com.tserp.channel.adapter.ali.Ali1688PublishForm form = cn.hutool.json.JSONUtil.toBean(
                cn.hutool.json.JSONUtil.toJsonStr(body.get("form")), com.tserp.channel.adapter.ali.Ali1688PublishForm.class);
        return Result.ok(publishService.publish(isbn13, mode, grade, bookItemId, form));
    }

    @Operation(summary = "取 1688 授权跳转 URL", description = "管理端点此打开 1688 授权页；授权后自动回跳落 token")
    @GetMapping("/api/admin/system/shop/ali1688/authorize-url")
    public Result<Map<String, String>> authorizeUrl() {
        String url = adapter.buildAuthorizeUrl("tserp-" + System.currentTimeMillis());
        return Result.ok(Map.of("url", url));
    }

    @Operation(summary = "测试建品", description = "⚠️ 会在店铺产生公开商品！body: isbn13/price/catId/sendAddressId/imageUrl")
    @PostMapping("/api/admin/system/shop/ali1688/test-publish")
    public Result<com.tserp.channel.adapter.PublishResult> testPublish(@RequestBody Map<String, Object> body) {
        String isbn = String.valueOf(body.get("isbn13"));
        java.math.BigDecimal price = new java.math.BigDecimal(String.valueOf(body.getOrDefault("price", "9.90")));
        long catId = Long.parseLong(String.valueOf(body.get("catId")));
        Long sendAddr = body.get("sendAddressId") == null ? null : Long.valueOf(String.valueOf(body.get("sendAddressId")));
        String img = body.get("imageUrl") == null ? null : String.valueOf(body.get("imageUrl"));
        return Result.ok(adapter.publishTest(isbn, price, catId, sendAddr, img));
    }

    @Operation(summary = "测试物流公司列表", description = "只读；验证发货接口(同命名空间/令牌)鉴权，不产生发货副作用")
    @GetMapping("/api/admin/system/shop/ali1688/test-carriers")
    public Result<Map<String, String>> testCarriers() {
        return Result.ok(adapter.logisticsCompaniesForTest());
    }

    @Operation(summary = "测试拉订单", description = "宽时间窗拉单验证令牌/联调；days=回溯天数")
    @GetMapping("/api/admin/system/shop/ali1688/test-orders")
    public Result<Map<String, Object>> testOrders(@RequestParam(defaultValue = "7") int days) {
        List<com.tserp.channel.adapter.ChannelOrderDTO> orders =
                adapter.pullOrders(LocalDateTime.now().minusDays(days));
        return Result.ok(Map.of("count", orders.size(),
                "sample", orders.stream().limit(10).toList()));
    }

    @Operation(summary = "搜 1688 叶子类目", description = "按关键字(旧书/二手书/图书)搜类目，拿 categoryId 配 default-category-id")
    @GetMapping("/api/admin/system/shop/ali1688/categories")
    public Result<List<Map<String, Object>>> categories(@RequestParam String keyword) {
        return Result.ok(adapter.searchCategories(keyword));
    }

    @Operation(summary = "导出类目属性 schema", description = "看某叶子类目要填哪些属性(必填/候选)，校准全字段发布")
    @GetMapping("/api/admin/system/shop/ali1688/category-schema")
    public Result<Map<String, Object>> categorySchema(@RequestParam long catId) {
        return Result.ok(adapter.dumpCategorySchema(catId));
    }

    @Operation(summary = "1688 授权回调", description = "1688 授权后浏览器回跳，code 换 access_token 落库（AES）")
    @GetMapping(value = "/api/open/callback/ali1688/oauth", produces = MediaType.TEXT_HTML_VALUE)
    public String callback(@RequestParam(required = false) String code,
                           @RequestParam(required = false) String state) {
        if (code == null || code.isBlank()) {
            return html("授权失败", "未收到 code（用户取消或参数缺失）。");
        }
        try {
            LocalDateTime expireAt = adapter.bindByCode(code);
            log.info("[1688] OAuth 授权成功 state={} 过期={}", state, expireAt);
            return html("授权成功", "1688 店铺已授权，token 到期时间：" + expireAt + "。可关闭本页。");
        } catch (Exception e) {
            log.error("[1688] OAuth 换 token 失败", e);
            return html("授权失败", "换 token 失败：" + e.getMessage());
        }
    }

    private static String html(String title, String msg) {
        return "<!doctype html><html lang=\"zh\"><head><meta charset=\"utf-8\">"
                + "<meta name=\"viewport\" content=\"width=device-width,initial-scale=1\">"
                + "<title>" + title + "</title></head>"
                + "<body style=\"font-family:system-ui;display:flex;min-height:100vh;margin:0;"
                + "align-items:center;justify-content:center;background:#f6f7f9\">"
                + "<div style=\"padding:32px 40px;background:#fff;border-radius:12px;"
                + "box-shadow:0 14px 30px -22px rgba(16,24,40,.3);text-align:center\">"
                + "<h2 style=\"margin:0 0 8px;color:#111\">" + title + "</h2>"
                + "<p style=\"margin:0;color:#667085\">" + msg + "</p></div></body></html>";
    }
}
