package com.tserp.oms.recipient;

import com.tserp.api.dto.recipient.RecipientPlain;
import com.tserp.api.dto.recipient.RecipientView;

/**
 * 敏感数据网关（横切，06 文档 §5）：收件人明文的唯一进出口。
 * <ul>
 *   <li>{@link #store} —— 渠道拉单/回调把收件人交给网关，按来源封装入库，主库只落密文/隐私号；</li>
 *   <li>{@link #masked} —— 报表/客服/列表/Admin 一律拿脱敏视图，PDD_PROXY 不解密；</li>
 *   <li>{@link #forShipping} —— 仅发货打单一步还原明文（SELF 本地解密，PDD_PROXY 走代理）。</li>
 * </ul>
 * 合规红线：明文不入库、不入日志、不入 URL；除 forShipping 外任何路径都不得拿到明文。
 *
 * @author tserp
 */
public interface RecipientGateway {

    /** 存收件人：按 source 封装（默认 SELF），主库只落密文。plain 为 null 则不落库。 */
    void store(Long orderId, RecipientPlain plain);

    /** 脱敏视图：SELF 解密后掩码；PDD_PROXY 不解密仅回隐私号+占位。无记录返回 null。 */
    RecipientView masked(Long orderId);

    /** 发货打单还原明文（唯一出口）。PDD_PROXY 未接入代理时抛明确错误，应改用隐私号。 */
    RecipientPlain forShipping(Long orderId);
}
