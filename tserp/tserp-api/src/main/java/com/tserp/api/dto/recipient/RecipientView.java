package com.tserp.api.dto.recipient;

import lombok.Builder;
import lombok.Data;

/**
 * 收件人脱敏视图（报表/客服/列表/Admin 一律拿此，永不含明文）。
 * PDD_PROXY 来源不解密，仅回隐私号 + 占位掩码；SELF 来源由网关解密后掩码。
 *
 * @author tserp
 */
@Data
@Builder
public class RecipientView {

    private Long orderId;
    private String maskedName;
    private String maskedPhone;
    private String maskedAddress;
    private String privacyNo;
    /** SELF / PDD_PROXY */
    private String decryptSource;
}
