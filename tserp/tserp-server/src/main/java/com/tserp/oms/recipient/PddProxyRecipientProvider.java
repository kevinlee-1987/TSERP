package com.tserp.oms.recipient;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import org.springframework.stereotype.Component;

/**
 * 拼多多收件人：明文只在拼多多云代理（tserp-pdd-proxy）内解密，主库永不落明文、永不本地可解（硬约束6）。
 * <p>入库封装为透传——拼多多回调给的就是代理密文/隐私号，主库原样存。
 * <p>发货打单还原需调 tserp-pdd-proxy（mTLS，拼多多云部署）。该模块 T6.3 打通拼多多全链路时落地；
 * 此前调用 {@link #open} 明确抛错而非假装成功（Mock-first 诚实降级），打单侧应优先用隐私号。
 *
 * @author tserp
 */
@Component
public class PddProxyRecipientProvider implements RecipientCryptoProvider {

    @Override
    public String source() {
        return PDD_PROXY;
    }

    @Override
    public String seal(String value) {
        // 拼多多密文透传：主库不加密也不解密，仅存代理密文
        return value;
    }

    @Override
    public String open(String sealed) {
        throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                "拼多多收件人需 tserp-pdd-proxy(拼多多云) 解密，主库不可还原明文；请用隐私号呼叫或待 T6.3 接入代理");
    }

    @Override
    public boolean canOpenLocally() {
        return false;
    }
}
