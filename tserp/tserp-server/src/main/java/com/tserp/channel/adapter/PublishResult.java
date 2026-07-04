package com.tserp.channel.adapter;

import lombok.Builder;
import lombok.Data;

/**
 * 上架结果
 *
 * @author tserp
 */
@Data
@Builder
public class PublishResult {

    private boolean success;

    /** 平台商品ID；RPA 半自动通道上架前为空 */
    private String channelItemId;

    /** true=已生成任务单等待 RPA/人工执行（多抓鱼/转转通道） */
    private boolean pendingManual;

    private String failReason;
}
