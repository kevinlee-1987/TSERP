package com.tserp.product.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.listing.ListingVO;
import com.tserp.api.dto.listing.PendingListingVO;
import com.tserp.api.dto.listing.PublishRequest;

import java.util.List;

/**
 * 商品链接服务（AGGR/SINGLE 双模式，03 文档 6.2/6.7）
 *
 * @author tserp
 */
public interface ListingService {

    /**
     * 发布上架：每渠道一条 listing。
     * AGGR：Service 层校验同 渠道+店铺+ISBN+品相 唯一，qty=在库数；
     * SINGLE：单册单链接（DB 唯一键防重），qty=1。
     */
    List<ListingVO> publish(PublishRequest req);

    /** 手动下架 */
    void offShelf(Long listingId);

    /**
     * 跨渠道可售数同步（03 文档 6.2 步骤4，STOCK_SYNC_EVENT 消费端逻辑）：
     * 对同 ISBN+品相 全部活跃 AGGR 链接：
     *   avail>0 → updateStock（聚合只减库存不下架），SOLD_OUT 自动恢复 ON_SALE（补货）；
     *   avail=0 → offShelf 且置 SOLD_OUT（售罄才下架）。
     * 每渠道独立重试3次（指数退避），终态失败 → FAILED + 告警。
     *
     * @return 触达的渠道链接数
     */
    int syncChannels(String isbn13, String conditionGrade, int avail);

    /** 单册链接售出：售出渠道置 SOLD_OUT，其余渠道同册链接下架（6.2） */
    void onSingleSold(Long soldListingId);

    PageVO<ListingVO> page(long current, long size, String channel, String status, String mode);

    /** 按平台商品ID回查（拉单/回调映射订单用） */
    java.util.Optional<com.tserp.product.entity.Listing> findByChannelItemId(String channelItemId);

    /** 待上架队列：在库但无活跃 AGGR 链接的 ISBN+品相 组合 */
    List<PendingListingVO> pending();

    /**
     * 滞销降价（PRD 3.4）：对在售 AGGR 链接，按组内最老在库册的库龄匹配降价档
     * （tiers 需按 ageDays 降序），新价 = 组内最高参考价 × 折扣；
     * 价格有变则更新本地并调渠道 updatePrice。
     *
     * @return 实际调价的链接数
     */
    int applyMarkdown(List<com.tserp.pricing.job.MarkdownJob.MarkdownTier> tiers);
}
