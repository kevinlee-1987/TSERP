package com.tserp.channel.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 平台店铺授权（秘钥 AES 加密列，T5.5 接真实 OAuth）
 *
 * @author tserp
 */
@Data
@TableName("channel_shop")
public class ChannelShop {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String channel;
    private String shopName;
    private String appKey;
    private String appSecretEnc;
    private String accessTokenEnc;
    private String refreshTokenEnc;
    private LocalDateTime tokenExpireAt;
    private Integer enabled;
    private LocalDateTime createdAt;
}
