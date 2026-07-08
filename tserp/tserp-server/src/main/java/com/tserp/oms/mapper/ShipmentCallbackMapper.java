package com.tserp.oms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.oms.entity.ShipmentCallback;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 发货回传补传队列 Mapper。
 *
 * @author tserp
 */
public interface ShipmentCallbackMapper extends BaseMapper<ShipmentCallback> {

    /** 按订单 upsert：失败重入时更新承运商/单号/状态/重试时间，累加 attempts。 */
    @Insert("INSERT INTO shipment_callback "
            + "(order_id, channel, channel_order_no, carrier, tracking_no, status, attempts, last_error, next_retry_at) "
            + "VALUES (#{orderId},#{channel},#{channelOrderNo},#{carrier},#{trackingNo},#{status},#{attempts},#{lastError},#{nextRetryAt}) "
            + "ON DUPLICATE KEY UPDATE carrier=VALUES(carrier), tracking_no=VALUES(tracking_no), "
            + "status=VALUES(status), attempts=VALUES(attempts), last_error=VALUES(last_error), "
            + "next_retry_at=VALUES(next_retry_at)")
    int upsert(ShipmentCallback c);

    /** 取到期可自动重试的补传任务（PENDING 且 next_retry_at<=now）；FAILED 已耗尽自动重试转人工。 */
    @Select("SELECT * FROM shipment_callback WHERE status = 'PENDING' "
            + "AND (next_retry_at IS NULL OR next_retry_at <= #{now}) "
            + "ORDER BY next_retry_at ASC, id ASC LIMIT #{limit}")
    List<ShipmentCallback> findDue(@Param("now") LocalDateTime now, @Param("limit") int limit);
}
