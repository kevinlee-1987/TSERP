package com.tserp.oms.controller;

import cn.dev33.satoken.stp.StpUtil;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.order.AfterSaleDTO;
import com.tserp.api.dto.order.MockOrderInjectRequest;
import com.tserp.api.dto.order.OrderVO;
import com.tserp.api.dto.order.ShipRequest;
import com.tserp.channel.adapter.ChannelOrderDTO;
import com.tserp.channel.adapter.MockOrderStore;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.result.Result;
import com.tserp.oms.job.OrderPullJob;
import com.tserp.oms.service.OrderService;
import com.tserp.oms.service.ShippingService;
import com.tserp.product.service.ListingService;
import org.springframework.web.bind.annotation.PathVariable;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Map;

/**
 * 订单管理（03 文档 5.2）
 *
 * @author tserp
 */
@Tag(name = "Admin-订单")
@RestController
@RequestMapping("/api/admin/order")
@RequiredArgsConstructor
public class AdminOrderController {

    private final OrderService orderService;
    private final OrderPullJob orderPullJob;
    private final MockOrderStore mockOrderStore;
    private final ListingService listingService;
    private final ShippingService shippingService;

    @Operation(summary = "发货", description = "V1 手录单号+称重；出库 SOLD + OUTBOUND 流水 + 渠道回传")
    @PostMapping("/{id}/ship")
    public Result<Void> ship(@PathVariable Long id, @Valid @RequestBody ShipRequest req) {
        shippingService.ship(id, req, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }

    @Operation(summary = "创建售后单", description = "RETURN 退货收货即转质检中")
    @PostMapping("/aftersale/create")
    public Result<Long> afterSaleCreate(@Valid @RequestBody AfterSaleDTO.CreateRequest req) {
        return Result.ok(shippingService.createAfterSale(req));
    }

    @Operation(summary = "退货质检", description = "RESALE 重上架(可降档) / SCRAP 报废")
    @PostMapping("/aftersale/{id}/recheck")
    public Result<Void> afterSaleRecheck(@PathVariable Long id,
                                         @Valid @RequestBody AfterSaleDTO.RecheckRequest req) {
        shippingService.recheck(id, req, StpUtil.getLoginIdAsLong());
        return Result.ok();
    }

    @Operation(summary = "售后单分页")
    @GetMapping("/aftersale/page")
    public Result<PageVO<AfterSaleDTO>> afterSalePage(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String status) {
        return Result.ok(shippingService.afterSalePage(current, size, status));
    }

    @Operation(summary = "订单分页")
    @GetMapping("/page")
    public Result<PageVO<OrderVO>> page(
            @RequestParam(defaultValue = "1") long current,
            @RequestParam(defaultValue = "20") long size,
            @RequestParam(required = false) String channel,
            @RequestParam(required = false) String status) {
        return Result.ok(orderService.page(current, size, channel, status));
    }

    @Operation(summary = "手动触发全渠道拉单")
    @PostMapping("/pull-now")
    public Result<Map<String, Object>> pullNow() {
        return Result.ok(Map.of("ingested", orderPullJob.pullNow()));
    }

    @Operation(summary = "Mock 渠道注入订单", description = "联调用：向 Mock 渠道塞一笔已付款订单，等拉单 Job 消费")
    @PostMapping("/mock-inject")
    public Result<String> mockInject(@Valid @RequestBody MockOrderInjectRequest req) {
        BigDecimal price = req.getPrice() != null ? req.getPrice()
                : listingService.findByChannelItemId(req.getChannelItemId())
                        .map(l -> l.getPrice())
                        .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "平台商品ID不存在"));
        String orderNo = "MO" + System.currentTimeMillis();
        mockOrderStore.inject(req.getChannel(), ChannelOrderDTO.builder()
                .channelOrderNo(orderNo)
                .channelItemId(req.getChannelItemId())
                .qty(1)
                .price(price)
                .freight(BigDecimal.ZERO)
                .buyerNick(req.getBuyerNick())
                .paidAt(LocalDateTime.now())
                .build());
        return Result.ok(orderNo);
    }
}
