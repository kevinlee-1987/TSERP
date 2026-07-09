package com.tserp.oms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.oms.recipient.OrderRecipient;
import org.apache.ibatis.annotations.Insert;

/**
 * 订单收件人脱敏 Mapper。
 *
 * @author tserp
 */
public interface OrderRecipientMapper extends BaseMapper<OrderRecipient> {

    /** 按 order_id upsert（回调重放/纠正收件人时覆盖密文与来源）。 */
    @Insert("INSERT INTO order_recipient "
            + "(order_id, name_enc, phone_enc, addr_enc, privacy_no, decrypt_source) "
            + "VALUES (#{orderId},#{nameEnc},#{phoneEnc},#{addrEnc},#{privacyNo},#{decryptSource}) "
            + "ON DUPLICATE KEY UPDATE name_enc=VALUES(name_enc), phone_enc=VALUES(phone_enc), "
            + "addr_enc=VALUES(addr_enc), privacy_no=VALUES(privacy_no), decrypt_source=VALUES(decrypt_source)")
    int upsert(OrderRecipient r);
}
