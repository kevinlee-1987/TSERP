package com.tserp.oms.recipient;

import com.tserp.api.dto.recipient.RecipientPlain;
import com.tserp.api.dto.recipient.RecipientView;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.crypto.AesCipher;
import com.tserp.oms.mapper.OrderRecipientMapper;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 敏感数据网关实现：按来源路由 {@link RecipientCryptoProvider} 完成封装/掩码/还原。
 *
 * @author tserp
 */
@Slf4j
@Service
public class RecipientGatewayImpl implements RecipientGateway {

    private final OrderRecipientMapper mapper;
    private final Map<String, RecipientCryptoProvider> providers;

    public RecipientGatewayImpl(OrderRecipientMapper mapper, List<RecipientCryptoProvider> providerList) {
        this.mapper = mapper;
        this.providers = providerList.stream()
                .collect(Collectors.toMap(RecipientCryptoProvider::source, Function.identity()));
    }

    @Override
    public void store(Long orderId, RecipientPlain plain) {
        if (plain == null) {
            return;
        }
        RecipientCryptoProvider provider = provider(
                plain.getSource() == null ? RecipientCryptoProvider.SELF : plain.getSource());
        OrderRecipient r = new OrderRecipient();
        r.setOrderId(orderId);
        r.setNameEnc(provider.seal(plain.getName()));
        r.setPhoneEnc(provider.seal(plain.getPhone()));
        r.setAddrEnc(provider.seal(plain.getAddress()));
        r.setPrivacyNo(plain.getPrivacyNo());
        r.setDecryptSource(provider.source());
        mapper.upsert(r);
    }

    @Override
    public RecipientView masked(Long orderId) {
        OrderRecipient r = mapper.selectById(orderId);
        if (r == null) {
            return null;
        }
        RecipientCryptoProvider provider = provider(r.getDecryptSource());
        RecipientView.RecipientViewBuilder b = RecipientView.builder()
                .orderId(orderId)
                .privacyNo(r.getPrivacyNo())
                .decryptSource(r.getDecryptSource());
        if (provider.canOpenLocally()) {
            b.maskedName(AesCipher.mask(provider.open(r.getNameEnc())))
                    .maskedPhone(AesCipher.mask(provider.open(r.getPhoneEnc())))
                    .maskedAddress(AesCipher.mask(provider.open(r.getAddrEnc())));
        } else {
            // 不可本地解密（拼多多）：不还原，占位掩码，联系走隐私号
            b.maskedName("****").maskedPhone(r.getPrivacyNo() != null ? r.getPrivacyNo() : "****")
                    .maskedAddress("****");
        }
        return b.build();
    }

    @Override
    public RecipientPlain forShipping(Long orderId) {
        OrderRecipient r = mapper.selectById(orderId);
        if (r == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "订单无收件人信息: " + orderId);
        }
        RecipientCryptoProvider provider = provider(r.getDecryptSource());
        return RecipientPlain.builder()
                .name(provider.open(r.getNameEnc()))
                .phone(provider.open(r.getPhoneEnc()))
                .address(provider.open(r.getAddrEnc()))
                .privacyNo(r.getPrivacyNo())
                .source(r.getDecryptSource())
                .build();
    }

    private RecipientCryptoProvider provider(String source) {
        RecipientCryptoProvider p = providers.get(source);
        if (p == null) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "未知收件人加解密来源: " + source);
        }
        return p;
    }
}
