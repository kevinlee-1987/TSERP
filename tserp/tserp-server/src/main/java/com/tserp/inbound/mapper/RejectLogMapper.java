package com.tserp.inbound.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.inbound.RejectLogVO;
import com.tserp.inbound.entity.RejectLog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

/**
 * 分拣打回/报废台账 Mapper。台账分页 join 书名与分拣员，
 * 同 acquisition/finance 只读聚合的既定跨表例外。
 *
 * @author tserp
 */
public interface RejectLogMapper extends BaseMapper<RejectLog> {

    /** 幂等入账：request_id 唯一，重放 INSERT IGNORE 返回 0。 */
    @Insert("INSERT IGNORE INTO reject_log "
            + "(request_id, isbn13, grade, decision, defect_tags, batch_id, operator_id) VALUES "
            + "(#{requestId},#{isbn13},#{grade},#{decision},#{defectTags},#{batchId},#{operatorId})")
    int insertIgnore(RejectLog r);

    /** 台账分页（Admin）：可选按 ISBN/决定过滤。 */
    @Select("<script>SELECT r.id, r.isbn13, c.title AS title, r.grade, r.decision, "
            + "r.defect_tags AS defectTags, r.batch_id AS batchId, r.operator_id AS operatorId, "
            + "u.real_name AS operatorName, r.created_at AS createdAt "
            + "FROM reject_log r "
            + "LEFT JOIN book_catalog c ON c.isbn13 = r.isbn13 "
            + "LEFT JOIN sys_user u ON u.id = r.operator_id "
            + "<where>"
            + "<if test='isbn != null and isbn != \"\"'> AND r.isbn13 = #{isbn}</if>"
            + "<if test='decision != null and decision != \"\"'> AND r.decision = #{decision}</if>"
            + "</where> ORDER BY r.created_at DESC, r.id DESC</script>")
    IPage<RejectLogVO> pageLedger(Page<RejectLogVO> page,
                                  @Param("isbn") String isbn,
                                  @Param("decision") String decision);
}
