package com.tserp.system.controller;

import com.tserp.api.dto.PageVO;
import com.tserp.channel.service.ShopService;
import com.tserp.common.result.Result;
import com.tserp.system.entity.OperationLog;
import com.tserp.system.entity.SysMessage;
import com.tserp.system.service.MessageService;
import com.tserp.system.service.OperationLogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 系统管理（03 文档 5.2：/shop /log + 消息中心）
 *
 * @author tserp
 */
@Tag(name = "Admin-系统管理")
@RestController
@RequestMapping("/api/admin/system")
@RequiredArgsConstructor
public class AdminSystemController {

    private final ShopService shopService;
    private final MessageService messageService;
    private final OperationLogService operationLogService;

    // ---- 店铺授权 ----

    @Operation(summary = "店铺授权列表", description = "秘钥脱敏展示")
    @GetMapping("/shop/list")
    public Result<List<Map<String, Object>>> shopList() {
        return Result.ok(shopService.list());
    }

    @Operation(summary = "保存授权信息", description = "appSecret AES 加密入库；OAuth 跳转随真实平台应用接入")
    @PostMapping("/shop/{id}/save")
    public Result<Void> shopSave(@PathVariable Long id, @RequestBody Map<String, Object> body) {
        shopService.save(id,
                (String) body.get("appKey"),
                (String) body.get("appSecret"),
                (String) body.get("accessToken"),
                (String) body.get("refreshToken"),
                body.get("enabled") == null ? null : Boolean.valueOf(String.valueOf(body.get("enabled"))));
        return Result.ok();
    }

    @Operation(summary = "手动触发 token 刷新", description = "刷新3天内到期的启用店铺（夜间 Job 同逻辑）")
    @PostMapping("/shop/token-refresh")
    public Result<Map<String, Object>> tokenRefresh() {
        return Result.ok(Map.of("refreshed", shopService.refreshExpiring(3)));
    }

    @Operation(summary = "设置店铺 token 到期时间（联调用）")
    @PostMapping("/shop/{id}/token-expire")
    public Result<Void> setTokenExpire(@PathVariable Long id, @RequestParam String expireAt) {
        shopService.setTokenExpire(id, LocalDateTime.parse(expireAt));
        return Result.ok();
    }

    // ---- 消息中心 ----

    @Operation(summary = "消息分页")
    @GetMapping("/message/page")
    public Result<PageVO<SysMessage>> messagePage(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) Boolean unreadOnly) {
        return Result.ok(messageService.page(current, size, unreadOnly));
    }

    @Operation(summary = "未读数")
    @GetMapping("/message/unread-count")
    public Result<Long> unreadCount() {
        return Result.ok(messageService.unreadCount());
    }

    @Operation(summary = "标记已读")
    @PostMapping("/message/{id}/read")
    public Result<Void> markRead(@PathVariable Long id) {
        messageService.markRead(id);
        return Result.ok();
    }

    @Operation(summary = "全部已读")
    @PostMapping("/message/read-all")
    public Result<Void> markAllRead() {
        messageService.markAllRead();
        return Result.ok();
    }

    // ---- 操作日志 ----

    @Operation(summary = "操作日志分页")
    @GetMapping("/log/page")
    public Result<PageVO<OperationLog>> logPage(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String module) {
        return Result.ok(operationLogService.page(current, size, module));
    }
}
