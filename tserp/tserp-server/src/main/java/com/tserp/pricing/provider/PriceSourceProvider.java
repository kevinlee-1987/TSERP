package com.tserp.pricing.provider;

import java.util.Optional;

/**
 * 价格源统一抽象（03 文档 6.3）。
 * 实现优先级: ThirdPartyPriceProvider(第三方数据服务) > SpiderPriceProvider(自建爬虫, T1.2b
 * 由 tserp-spider 模块回写快照, 不实现本接口的实时调用) ; 快照兜底逻辑在 PriceService 内。
 *
 * @author tserp
 */
public interface PriceSourceProvider {

    /**
     * 实时抓取指定 ISBN 的孔网在售价格分布
     *
     * @return 未收录返回 empty；不可用/失败抛异常由调用方切换下一优先级
     */
    Optional<PriceInfo> fetch(String isbn13);

    /** 数字越小优先级越高 */
    int priority();

    /** 熔断/超额时返回 false，调用方跳过该源 */
    boolean available();
}
