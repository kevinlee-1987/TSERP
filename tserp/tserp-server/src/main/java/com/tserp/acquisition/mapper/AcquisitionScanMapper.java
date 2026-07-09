package com.tserp.acquisition.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.acquisition.entity.AcquisitionScan;
import com.tserp.api.dto.acquisition.AcquisitionIndexRow;
import com.tserp.api.dto.acquisition.AcquisitionLedgerVO;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * 收书台账 Mapper。含两条只读聚合查询（离线索引 / 台账分页），
 * 跨 price_snapshot / book_catalog / book_item / sys_user 联表，
 * 同 finance.ReportMapper 只读聚合的既定例外。
 *
 * @author tserp
 */
public interface AcquisitionScanMapper extends BaseMapper<AcquisitionScan> {

    /**
     * 离线评估索引（增量）：每 ISBN 取最新快照，join 书目取黑名单/原价，子查询算在库同书数。
     * captured_at &gt; since 的才回（since=epoch 起点即全量）。按时间升序做游标分页。
     */
    @Select("SELECT s.isbn13 AS isbn13, c.title AS title, s.median_price AS medianPrice, "
            + "s.on_sale_count AS onSaleCount, s.captured_at AS capturedAt, "
            + "CAST(UNIX_TIMESTAMP(s.captured_at) * 1000 AS SIGNED) AS capturedAtMillis, c.orig_price AS origPrice, "
            + "(c.status = 'blacklist') AS blacklist, "
            + "(SELECT COUNT(*) FROM book_item bi WHERE bi.isbn13 = s.isbn13 AND bi.status = 'IN_STOCK') AS inStock "
            + "FROM price_snapshot s "
            + "JOIN (SELECT isbn13, MAX(captured_at) mx FROM price_snapshot WHERE captured_at > #{since} GROUP BY isbn13) t "
            + "  ON t.isbn13 = s.isbn13 AND t.mx = s.captured_at "
            + "JOIN book_catalog c ON c.isbn13 = s.isbn13 AND c.deleted = 0 "
            + "ORDER BY s.captured_at ASC, s.isbn13 ASC LIMIT #{limit}")
    List<AcquisitionIndexRow> indexDelta(@Param("since") LocalDateTime since, @Param("limit") int limit);

    /** 幂等入账：request_id 唯一，重放 INSERT IGNORE 返回 0。 */
    @Insert("INSERT IGNORE INTO acquisition_scan "
            + "(request_id, isbn13, buyer_id, grade, suggestion, suggest_buy_price, actual_buy_price, "
            + "decision, ref_price, median_price, device, scanned_at) VALUES "
            + "(#{requestId},#{isbn13},#{buyerId},#{grade},#{suggestion},#{suggestBuyPrice},#{actualBuyPrice},"
            + "#{decision},#{refPrice},#{medianPrice},#{device},#{scannedAt})")
    int insertIgnore(AcquisitionScan a);

    /** 台账分页（Admin）：join 书名与收书员姓名，可选按 ISBN/收书员/决定过滤。 */
    @Select("<script>SELECT a.id, a.isbn13, c.title AS title, a.buyer_id AS buyerId, u.real_name AS buyerName, "
            + "a.grade, a.suggestion, a.suggest_buy_price AS suggestBuyPrice, a.actual_buy_price AS actualBuyPrice, "
            + "a.decision, a.ref_price AS refPrice, a.median_price AS medianPrice, a.device, "
            + "a.scanned_at AS scannedAt, a.created_at AS createdAt "
            + "FROM acquisition_scan a "
            + "LEFT JOIN book_catalog c ON c.isbn13 = a.isbn13 "
            + "LEFT JOIN sys_user u ON u.id = a.buyer_id "
            + "<where>"
            + "<if test='isbn != null and isbn != \"\"'> AND a.isbn13 = #{isbn}</if>"
            + "<if test='buyerId != null'> AND a.buyer_id = #{buyerId}</if>"
            + "<if test='decision != null and decision != \"\"'> AND a.decision = #{decision}</if>"
            + "</where> ORDER BY a.scanned_at DESC, a.id DESC</script>")
    IPage<AcquisitionLedgerVO> pageLedger(Page<AcquisitionLedgerVO> page,
                                          @Param("isbn") String isbn,
                                          @Param("buyerId") Long buyerId,
                                          @Param("decision") String decision);
}
