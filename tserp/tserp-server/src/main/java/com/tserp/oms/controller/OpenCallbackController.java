package com.tserp.oms.controller;

import com.tserp.channel.adapter.ChannelAfterSaleDTO;
import com.tserp.channel.adapter.ChannelOrderDTO;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.result.Result;
import com.tserp.oms.service.AfterSaleOrderService;
import com.tserp.oms.service.OrderService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/**
 * 渠道回调入口（03 文档 5.3）：验签 → 落库 → 锁库存。
 * 各平台真实验签规则随适配器接入（T5.x）实现，当前为共享密钥校验。
 *
 * @author tserp
 */
@Slf4j
@Tag(name = "Open-渠道回调")
@RestController
@RequestMapping("/api/open/callback")
@RequiredArgsConstructor
public class OpenCallbackController {

    private final OrderService orderService;
    private final AfterSaleOrderService afterSaleOrderService;

    @Value("${tserp.callback.shared-secret:mock-secret}")
    private String sharedSecret;

    @Operation(summary = "订单推送回调", description = "请求头 X-Callback-Sign 验签")
    @PostMapping("/{channel}")
    public Result<Long> orderCallback(
            @PathVariable String channel,
            @RequestHeader(value = "X-Callback-Sign", required = false) String sign,
            @RequestBody ChannelOrderDTO dto) {
        verify(sign, channel, dto.getChannelOrderNo());
        return Result.ok(orderService.ingest(channel.toUpperCase(), dto));
    }

    @Operation(summary = "售后推送回调", description = "请求头 X-Callback-Sign 验签；落 canonical after_sale_order（幂等）")
    @PostMapping("/{channel}/after-sale")
    public Result<Void> afterSaleCallback(
            @PathVariable String channel,
            @RequestHeader(value = "X-Callback-Sign", required = false) String sign,
            @RequestBody ChannelAfterSaleDTO dto) {
        verify(sign, channel, dto.getChannelAfterSaleNo());
        afterSaleOrderService.ingest(channel.toUpperCase(), dto);
        return Result.ok();
    }

    private void verify(String sign, String channel, String bizNo) {
        if (!sharedSecret.equals(sign)) {
            log.warn("回调验签失败 channel={} no={}", channel, bizNo);
            throw new BizException(ErrorCode.FORBIDDEN, "验签失败");
        }
    }
}
