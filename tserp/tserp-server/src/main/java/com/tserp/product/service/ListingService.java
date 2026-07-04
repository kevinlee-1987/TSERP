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
     * 自动补货（6.7）：入库/退货重上架后，对同 ISBN+品相 的活跃 AGGR 链接
     * 同步最新可售数；SOLD_OUT 自动恢复 ON_SALE。
     * 注：当前同步直调各渠道适配器，T4.2 迁移到 Redis Stream 事件+重试。
     *
     * @return 触达的渠道链接数
     */
    int onItemInStock(String isbn13, String conditionGrade);

    PageVO<ListingVO> page(long current, long size, String channel, String status, String mode);

    /** 按平台商品ID回查（拉单/回调映射订单用） */
    java.util.Optional<com.tserp.product.entity.Listing> findByChannelItemId(String channelItemId);

    /** 待上架队列：在库但无活跃 AGGR 链接的 ISBN+品相 组合 */
    List<PendingListingVO> pending();
}
