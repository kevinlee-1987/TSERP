package com.tserp.pricing.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.pricing.entity.PriceSnapshot;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.time.LocalDateTime;
import java.util.List;

/**
 * @author tserp
 */
public interface PriceSnapshotMapper extends BaseMapper<PriceSnapshot> {

    /** captured_at 不早于 since 的 ISBN（去重）——判断快照是否仍新鲜，避免每日重爬 */
    @Select("SELECT DISTINCT isbn13 FROM price_snapshot WHERE captured_at >= #{since}")
    List<String> freshIsbns(@Param("since") LocalDateTime since);

    /** 批量取一组 ISBN 的最新一条快照（每 ISBN 取 id 最大者）——书目列表展示孔网价用。 */
    @Select("""
            <script>
            SELECT ps.* FROM price_snapshot ps
            JOIN (SELECT isbn13, MAX(id) mid FROM price_snapshot
                  WHERE isbn13 IN <foreach collection='isbns' item='i' open='(' separator=',' close=')'>#{i}</foreach>
                  GROUP BY isbn13) t ON ps.id = t.mid
            </script>
            """)
    List<PriceSnapshot> latestByIsbns(@Param("isbns") List<String> isbns);
}
