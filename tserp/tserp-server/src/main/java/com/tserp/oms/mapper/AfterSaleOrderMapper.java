package com.tserp.oms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.oms.entity.AfterSaleOrder;
import org.apache.ibatis.annotations.Insert;

/**
 * 售后单 Mapper。
 *
 * @author tserp
 */
public interface AfterSaleOrderMapper extends BaseMapper<AfterSaleOrder> {

    /** 按 (channel, channel_as_no) upsert（拉单/回调重放幂等，状态推进覆盖）。 */
    @Insert("INSERT INTO after_sale_order "
            + "(channel, channel_as_no, order_id, type, status, reason, refund_amount) "
            + "VALUES (#{channel},#{channelAsNo},#{orderId},#{type},#{status},#{reason},#{refundAmount}) "
            + "ON DUPLICATE KEY UPDATE order_id=VALUES(order_id), type=VALUES(type), "
            + "status=VALUES(status), reason=VALUES(reason), refund_amount=VALUES(refund_amount)")
    int upsert(AfterSaleOrder o);
}
