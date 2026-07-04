package com.tserp.pricing.service;

import com.tserp.api.dto.scan.PriceInfoVO;
import com.tserp.pricing.provider.PriceInfo;

import java.util.Optional;

/**
 * 价格读取与刷新（03 文档 6.3）
 *
 * @author tserp
 */
public interface PriceService {

    /**
     * 读路径：Redis(TTL 7d) → price_snapshot → 未命中异步入抓取队列。
     * 永不阻塞：未命中返回 empty（ISBN 已入高优先级队列，PDA 下拉重查）；
     * 快照超过 stale-days(默认30天) 时 stale=true 并触发低优先级刷新。
     */
    Optional<PriceInfoVO> getPriceInfo(String isbn13);

    /**
     * 实时刷新：按优先级调价格源链，成功落快照+写缓存。
     *
     * @return 所有源都未命中/失败返回 empty
     */
    Optional<PriceInfo> refresh(String isbn13);
}
