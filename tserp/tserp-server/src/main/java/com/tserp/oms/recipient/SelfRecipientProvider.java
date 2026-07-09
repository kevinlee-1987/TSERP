package com.tserp.oms.recipient;

import com.tserp.infra.crypto.AesCipher;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

/**
 * 自建平台收件人加解密：本网关 AES 直接加解密（淘系/抖店/1688 等给明文的平台）。
 * 主库存密文，发货打单时本地还原。
 *
 * @author tserp
 */
@Component
@RequiredArgsConstructor
public class SelfRecipientProvider implements RecipientCryptoProvider {

    private final AesCipher aesCipher;

    @Override
    public String source() {
        return SELF;
    }

    @Override
    public String seal(String value) {
        return aesCipher.encrypt(value);
    }

    @Override
    public String open(String sealed) {
        return aesCipher.decrypt(sealed);
    }

    @Override
    public boolean canOpenLocally() {
        return true;
    }
}
