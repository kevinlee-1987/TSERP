package com.tserp.channel.job;

import com.tserp.channel.service.ShopService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/**
 * 店铺 token 自动刷新 Job（03 文档 6.4：到期前3天刷新，失败告警）
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class TokenRefreshJob {

    private final ShopService shopService;

    @Scheduled(cron = "${tserp.channel.token-refresh-cron:0 0 4 * * ?}")
    public void nightlyRefresh() {
        int refreshed = shopService.refreshExpiring(3);
        if (refreshed > 0) {
            log.info("token 自动刷新完成: {} 个店铺", refreshed);
        }
    }
}
