package com.tserp.oms.controller;

import com.tserp.api.dto.recipient.RecipientView;
import com.tserp.common.result.Result;
import com.tserp.oms.recipient.RecipientGateway;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * Admin 订单收件人（脱敏）：只回掩码视图，明文永不出网关（合规红线）。
 * 发货打单的明文还原走服务内 {@link RecipientGateway#forShipping}，不经此 HTTP 接口。
 *
 * @author tserp
 */
@Tag(name = "Admin-收件人(脱敏)")
@RestController
@RequestMapping("/api/admin/order")
@RequiredArgsConstructor
public class AdminRecipientController {

    private final RecipientGateway recipientGateway;

    @Operation(summary = "订单收件人脱敏视图", description = "仅掩码/隐私号，永不返回明文")
    @GetMapping("/{orderId}/recipient")
    public Result<RecipientView> recipient(@PathVariable Long orderId) {
        return Result.ok(recipientGateway.masked(orderId));
    }
}
