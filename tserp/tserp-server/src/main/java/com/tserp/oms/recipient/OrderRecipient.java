package com.tserp.oms.recipient;

import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 订单收件人脱敏（canonical，主库不落明文）。
 * name/phone/addr 存密文（SELF=AES / PDD_PROXY=代理密文），明文只在敏感网关内还原。
 *
 * @author tserp
 */
@Data
@TableName("order_recipient")
public class OrderRecipient {

    /** 订单ID，1:1，非自增 */
    @TableId
    private Long orderId;

    private String nameEnc;
    private String phoneEnc;
    private String addrEnc;
    private String privacyNo;

    /** SELF / PDD_PROXY */
    private String decryptSource;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;
}
