package com.tserp.oms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.oms.entity.LogisticsOrder;
import org.apache.ibatis.annotations.Insert;

/**
 * 物流单 Mapper。
 *
 * @author tserp
 */
public interface LogisticsOrderMapper extends BaseMapper<LogisticsOrder> {

    /** 按 order_id upsert（发货回传/补传重入时更新承运商/单号/状态/时间，幂等）。 */
    @Insert("INSERT INTO logistics_order "
            + "(order_id, channel, carrier, tracking_no, status, pushed_at) "
            + "VALUES (#{orderId},#{channel},#{carrier},#{trackingNo},#{status},#{pushedAt}) "
            + "ON DUPLICATE KEY UPDATE carrier=VALUES(carrier), tracking_no=VALUES(tracking_no), "
            + "status=VALUES(status), pushed_at=VALUES(pushed_at)")
    int upsert(LogisticsOrder o);
}
