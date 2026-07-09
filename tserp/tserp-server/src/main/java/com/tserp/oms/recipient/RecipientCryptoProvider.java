package com.tserp.oms.recipient;

/**
 * 收件人字段加解密提供者（敏感网关的可插拔后端，06 文档 §5）。
 * 每平台的敏感数据差异都收敛在一个 provider 实现内：
 * 自建平台用 {@link SelfRecipientProvider}（本网关 AES），
 * 拼多多用 {@link PddProxyRecipientProvider}（明文只在拼多多云代理内还原，主库永不可解）。
 *
 * @author tserp
 */
public interface RecipientCryptoProvider {

    String SELF = "SELF";
    String PDD_PROXY = "PDD_PROXY";

    /** 来源码，与 order_recipient.decrypt_source 对应 */
    String source();

    /** 入库封装：SELF=AES 加密明文；PDD_PROXY=透传代理密文（不二次加密） */
    String seal(String value);

    /** 发货打单还原：SELF=AES 解密；PDD_PROXY=调拼多多云代理解密 */
    String open(String sealed);

    /** 本 provider 是否可在主库侧还原明文（PDD_PROXY 为 false，脱敏视图据此跳过解密） */
    boolean canOpenLocally();
}
