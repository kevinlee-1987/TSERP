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
}
