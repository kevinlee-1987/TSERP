package com.tserp.channel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 渠道发布配置：记住 per-ISBN 的类目选择 + 字段 override（1688 发布编辑器）。
 *
 * @author tserp
 */
@Data
@TableName("channel_publish_config")
public class ChannelPublishConfig {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String channel;
    private String isbn13;
    /** 记住的叶子类目 ID */
    private Long categoryId;
    /** 记住的字段 override（Ali1688PublishForm 的可编辑值，JSON） */
    private String payloadJson;
    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
