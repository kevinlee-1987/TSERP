package com.tserp.infra.crypto;

import cn.hutool.crypto.SecureUtil;
import cn.hutool.crypto.symmetric.AES;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * 秘钥加密存储（03 文档 7：敏感配置 AES 加密入库，密钥走环境变量 TSERP_ENC_KEY）
 *
 * @author tserp
 */
@Component
public class AesCipher {

    private final AES aes;

    public AesCipher(@Value("${tserp.enc-key:tserp-dev-key-please-override!}") String key) {
        // 密钥归一为 16 字节（生产环境务必用 TSERP_ENC_KEY 覆盖默认值）
        byte[] normalized = SecureUtil.md5(key).substring(0, 16).getBytes(StandardCharsets.UTF_8);
        this.aes = SecureUtil.aes(normalized);
    }

    public String encrypt(String plain) {
        return plain == null || plain.isBlank() ? null : aes.encryptBase64(plain);
    }

    public String decrypt(String cipher) {
        return cipher == null || cipher.isBlank() ? null : aes.decryptStr(cipher);
    }

    /** 脱敏展示：保留前3后2 */
    public static String mask(String plain) {
        if (plain == null || plain.length() < 6) {
            return plain == null ? null : "****";
        }
        return plain.substring(0, 3) + "****" + plain.substring(plain.length() - 2);
    }
}
