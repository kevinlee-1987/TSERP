package com.tserp.finance.mapper;

import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

/**
 * 报表只读聚合查询。
 * 说明：报表天然跨业务域，此处直接对表做只读聚合 SQL，
 * 不复用/不修改任何业务模块的 Mapper 与实体（跨模块规范的报表例外，只读）。
 *
 * @author tserp
 */
public interface ReportMapper {

    @Select("""
            SELECT DATE_FORMAT(inbound_at, '%Y-%m-%d') AS d, COUNT(*) AS cnt
            FROM book_item WHERE inbound_at >= #{since}
            GROUP BY d ORDER BY d
            """)
    List<Map<String, Object>> dailyInbound(@Param("since") LocalDateTime since);

    @Select("""
            SELECT DATE_FORMAT(created_at, '%Y-%m-%d') AS d, COUNT(*) AS cnt
            FROM stock_log WHERE action = 'OUTBOUND' AND created_at >= #{since}
            GROUP BY d ORDER BY d
            """)
    List<Map<String, Object>> dailyOutbound(@Param("since") LocalDateTime since);

    /**
     * 日销售额。兜底口径：渠道不回传付款时间(paid_at 为空)时按 created_at 计日，
     * 避免已付款订单因缺 paid_at 被漏计为 0（status 已排除未付/关闭单）。
     */
    @Select("""
            SELECT DATE_FORMAT(COALESCE(paid_at, created_at), '%Y-%m-%d') AS d, IFNULL(SUM(amount), 0) AS amt
            FROM orders
            WHERE COALESCE(paid_at, created_at) >= #{since} AND status NOT IN ('CLOSED', 'WAIT_PAY')
            GROUP BY d ORDER BY d
            """)
    List<Map<String, Object>> dailySales(@Param("since") LocalDateTime since);

    /** 利润-渠道维度（发货完成的订单口径） */
    @Select("""
            SELECT o.channel AS dimension,
                   COUNT(DISTINCT o.id) AS orderCount,
                   COUNT(oi.id) AS itemCount,
                   IFNULL(SUM(oi.price), 0) AS revenue,
                   IFNULL(SUM(bi.cost_allocated), 0) AS bookCost
            FROM orders o
            JOIN order_item oi ON oi.order_id = o.id
            JOIN book_item bi ON bi.id = oi.book_item_id
            WHERE o.status IN ('SHIPPED', 'FINISHED')
            GROUP BY o.channel
            """)
    List<Map<String, Object>> profitByChannel();

    /** 利润-批次维度 */
    @Select("""
            SELECT IFNULL(pb.batch_no, '(无批次)') AS dimension,
                   COUNT(DISTINCT o.id) AS orderCount,
                   COUNT(oi.id) AS itemCount,
                   IFNULL(SUM(oi.price), 0) AS revenue,
                   IFNULL(SUM(bi.cost_allocated), 0) AS bookCost
            FROM orders o
            JOIN order_item oi ON oi.order_id = o.id
            JOIN book_item bi ON bi.id = oi.book_item_id
            LEFT JOIN purchase_batch pb ON pb.id = bi.purchase_batch_id
            WHERE o.status IN ('SHIPPED', 'FINISHED')
            GROUP BY pb.batch_no
            """)
    List<Map<String, Object>> profitByBatch();

    /** 渠道维度的平台费与运费包材（订单级） */
    @Select("""
            SELECT o.channel AS dimension,
                   IFNULL(SUM(o.platform_fee), 0) AS platformFee,
                   IFNULL(SUM(s.ship_cost), 0) + IFNULL(SUM(s.pack_cost), 0) AS shipCost
            FROM orders o
            LEFT JOIN shipment s ON s.order_id = o.id
            WHERE o.status IN ('SHIPPED', 'FINISHED')
            GROUP BY o.channel
            """)
    List<Map<String, Object>> feesByChannel();

    @Select("""
            SELECT CASE
                     WHEN DATEDIFF(NOW(), inbound_at) <= 30 THEN '0-30天'
                     WHEN DATEDIFF(NOW(), inbound_at) <= 60 THEN '31-60天'
                     WHEN DATEDIFF(NOW(), inbound_at) <= 90 THEN '61-90天'
                     ELSE '90天以上'
                   END AS bucket,
                   COUNT(*) AS cnt,
                   IFNULL(SUM(ref_price), 0) AS refValue
            FROM book_item WHERE status = 'IN_STOCK'
            GROUP BY bucket
            """)
    List<Map<String, Object>> agingBuckets();

    @Select("""
            SELECT bi.sorter_id AS sorterId,
                   IFNULL(u.real_name, CONCAT('用户', bi.sorter_id)) AS sorterName,
                   DATE_FORMAT(bi.inbound_at, '%Y-%m-%d') AS d,
                   COUNT(*) AS cnt
            FROM book_item bi
            LEFT JOIN sys_user u ON u.id = bi.sorter_id
            WHERE bi.inbound_at >= #{since} AND bi.sorter_id IS NOT NULL
            GROUP BY bi.sorter_id, u.real_name, d
            ORDER BY d DESC, cnt DESC
            """)
    List<Map<String, Object>> sorterKpi(@Param("since") LocalDateTime since);

    /** 进货估值-供应商维度：批次数/册数/孔网估值(Σ ref_price)/成本(Σ批次成本，子查询避免逐册重复计) */
    @Select("""
            SELECT s.id AS supplierId, s.name AS supplierName,
                   (SELECT COUNT(*) FROM purchase_batch pb WHERE pb.supplier_id = s.id) AS batchCount,
                   (SELECT IFNULL(SUM(pb.total_cost), 0) FROM purchase_batch pb WHERE pb.supplier_id = s.id) AS totalCost,
                   (SELECT COUNT(*) FROM book_item bi JOIN purchase_batch pb2 ON pb2.id = bi.purchase_batch_id
                      WHERE pb2.supplier_id = s.id AND bi.status != 'SCRAP') AS itemCount,
                   (SELECT IFNULL(SUM(bi.ref_price), 0) FROM book_item bi JOIN purchase_batch pb3 ON pb3.id = bi.purchase_batch_id
                      WHERE pb3.supplier_id = s.id AND bi.status != 'SCRAP') AS estValue
            FROM supplier s
            ORDER BY estValue DESC
            """)
    List<Map<String, Object>> purchaseValueBySupplier();
}
