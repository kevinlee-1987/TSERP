package com.tserp.api.dto.recipient;

import lombok.Builder;
import lombok.Data;

/**
 * 收件人明文载体（渠道拉单/回调 → 敏感网关入库的入参；发货打单 → 网关出参）。
 * <p>字段语义随 {@code source}：
 * <ul>
 *   <li>SELF：name/phone/address 为明文，网关 AES 加密后入库；</li>
 *   <li>PDD_PROXY：name/phone/address 为拼多多云代理返回的密文（透传，网关不再加密），
 *       明文永不进主库，仅隐私号 {@code privacyNo} 可直接用于呼叫。</li>
 * </ul>
 * 主库永不落明文——本 DTO 只在敏感网关边界内短暂存在。
 *
 * @author tserp
 */
@Data
@Builder
public class RecipientPlain {

    private String name;
    private String phone;
    private String address;

    /** 平台隐私号（有则优先，不需解密即可呼叫） */
    private String privacyNo;

    /** SELF / PDD_PROXY，决定加解密路径 */
    private String source;
}
