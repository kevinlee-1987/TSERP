package com.tserp.oms.recipient;

import com.tserp.api.dto.recipient.RecipientPlain;
import com.tserp.api.dto.recipient.RecipientView;
import com.tserp.common.exception.BizException;
import com.tserp.infra.crypto.AesCipher;
import com.tserp.oms.mapper.OrderRecipientMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * 敏感数据网关：SELF 走本地 AES 可还原/掩码；PDD_PROXY 主库不落明文、不可本地解密。
 * 用 Mockito 内存 Mapper 桩绕开 DB，验证网关封装/掩码/还原三条路径的语义。
 *
 * @author tserp
 */
class RecipientGatewayTest {

    private RecipientGateway gateway;
    private Map<Long, OrderRecipient> store;

    @BeforeEach
    void setUp() {
        AesCipher aes = new AesCipher("unit-test-key");
        store = new HashMap<>();
        OrderRecipientMapper mapper = mock(OrderRecipientMapper.class);
        when(mapper.upsert(any(OrderRecipient.class))).thenAnswer(inv -> {
            OrderRecipient r = inv.getArgument(0);
            store.put(r.getOrderId(), r);
            return 1;
        });
        when(mapper.selectById(any())).thenAnswer(inv -> store.get((Long) inv.getArgument(0)));
        gateway = new RecipientGatewayImpl(mapper,
                List.of(new SelfRecipientProvider(aes), new PddProxyRecipientProvider()));
    }

    @Test
    @DisplayName("SELF: 主库落密文(非明文)，forShipping 能还原原文")
    void selfRoundtrip() {
        gateway.store(1L, RecipientPlain.builder()
                .name("张三丰").phone("13812345678").address("北京市海淀区中关村1号")
                .source(RecipientCryptoProvider.SELF).build());

        OrderRecipient row = store.get(1L);
        assertNotNull(row);
        // 主库不落明文
        assertFalse(row.getNameEnc().contains("张三丰"));
        assertFalse(row.getAddrEnc().contains("海淀"));
        assertEquals("SELF", row.getDecryptSource());

        RecipientPlain plain = gateway.forShipping(1L);
        assertEquals("张三丰", plain.getName());
        assertEquals("13812345678", plain.getPhone());
        assertEquals("北京市海淀区中关村1号", plain.getAddress());
    }

    @Test
    @DisplayName("SELF: 脱敏视图掩码手机号，不泄明文")
    void selfMasked() {
        gateway.store(2L, RecipientPlain.builder()
                .name("李四").phone("13987654321").address("上海市浦东新区世纪大道100号")
                .source(RecipientCryptoProvider.SELF).build());

        RecipientView view = gateway.masked(2L);
        assertNotNull(view);
        assertEquals("SELF", view.getDecryptSource());
        // 掩码保留前3后2，不含完整号码
        assertFalse(view.getMaskedPhone().contains("13987654321"));
        assertTrue(view.getMaskedPhone().startsWith("139"));
        assertTrue(view.getMaskedPhone().endsWith("21"));
    }

    @Test
    @DisplayName("PDD_PROXY: 主库存代理密文+隐私号，不可本地解密，掩码走隐私号")
    void pddProxyNotLocallyDecryptable() {
        // 拼多多回调给的是代理密文(此处用占位串模拟)，明文永不进主库
        gateway.store(3L, RecipientPlain.builder()
                .name("PDD_CIPHER_NAME").phone("PDD_CIPHER_PHONE").address("PDD_CIPHER_ADDR")
                .privacyNo("1069****8888_1234").source(RecipientCryptoProvider.PDD_PROXY).build());

        OrderRecipient row = store.get(3L);
        assertEquals("PDD_PROXY", row.getDecryptSource());
        // 透传：不二次加密
        assertEquals("PDD_CIPHER_NAME", row.getNameEnc());

        RecipientView view = gateway.masked(3L);
        assertEquals("1069****8888_1234", view.getMaskedPhone());
        assertEquals("****", view.getMaskedName());

        // 主库侧不可还原明文 → 抛明确错误（应改用隐私号）
        assertThrows(BizException.class, () -> gateway.forShipping(3L));
    }

    @Test
    @DisplayName("store(null) 不落库；masked 无记录返回 null")
    void nullSafe() {
        gateway.store(9L, null);
        assertNull(store.get(9L));
        assertNull(gateway.masked(9L));
    }
}
