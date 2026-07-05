package com.tserp.pricing.controller;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.common.result.Result;
import com.tserp.pricing.dto.SpiderReportReq;
import com.tserp.pricing.queue.PriceFetchQueue;
import com.tserp.pricing.service.PriceService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.ArrayList;
import java.util.List;

/**
 * 孔网抓价浏览器插件（T1.2b）对接：拉待抓 ISBN 队列 + 回填价格快照。
 * 走 open 免登录路径，请求头 X-Spider-Secret 共享密钥验签。
 *
 * @author tserp
 */
@Slf4j
@Tag(name = "Open-孔网抓价插件")
@RestController
@RequestMapping("/api/open/spider")
@RequiredArgsConstructor
public class OpenSpiderController {

    private static final int MAX_BATCH = 20;

    private final PriceFetchQueue fetchQueue;
    private final PriceService priceService;

    @Value("${tserp.spider.secret:mock-spider-secret}")
    private String secret;

    @Operation(summary = "拉取待抓 ISBN 队列", description = "高优先级先出，最多 max 个；出队即移除")
    @GetMapping("/next")
    public Result<List<String>> next(
            @RequestHeader(value = "X-Spider-Secret", required = false) String sign,
            @RequestParam(defaultValue = "5") int max) {
        checkSign(sign);
        int limit = Math.min(Math.max(max, 1), MAX_BATCH);
        List<String> batch = new ArrayList<>();
        for (int i = 0; i < limit; i++) {
            String isbn = fetchQueue.poll();
            if (isbn == null) {
                break;
            }
            batch.add(isbn);
        }
        return Result.ok(batch);
    }

    @Operation(summary = "回填价格快照", description = "插件抓到的孔网在售价格列表，服务端算 最低/中位/最高 落快照")
    @PostMapping("/report")
    public Result<Void> report(
            @RequestHeader(value = "X-Spider-Secret", required = false) String sign,
            @Valid @RequestBody SpiderReportReq req) {
        checkSign(sign);
        priceService.ingest(req.getIsbn13(), req.getPrices(), req.getOnSaleCount());
        return Result.ok();
    }

    private void checkSign(String sign) {
        if (!secret.equals(sign)) {
            log.warn("抓价插件验签失败");
            throw new BizException(ErrorCode.FORBIDDEN, "验签失败");
        }
    }
}
