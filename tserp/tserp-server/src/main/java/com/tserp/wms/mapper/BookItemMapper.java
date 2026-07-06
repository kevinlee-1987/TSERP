package com.tserp.wms.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.wms.entity.BookItem;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

import java.util.List;
import java.util.Map;

/**
 * @author tserp
 */
public interface BookItemMapper extends BaseMapper<BookItem> {

    /**
     * 库存聚合分页：ISBN+品相 维度的在库/锁定计数，SQL GROUP BY 分页。
     * keyword 为空时不过滤 ISBN。
     */
    @Select("""
            SELECT isbn13 AS isbn13, condition_grade AS conditionGrade,
                   SUM(status = 'IN_STOCK') AS inStockCount,
                   SUM(status = 'LOCKED') AS lockedCount
            FROM book_item
            WHERE status IN ('IN_STOCK', 'LOCKED')
              AND (#{keyword} IS NULL OR isbn13 = #{keyword})
            GROUP BY isbn13, condition_grade
            ORDER BY isbn13, condition_grade
            LIMIT #{offset}, #{size}
            """)
    List<Map<String, Object>> aggregatePage(@Param("keyword") String keyword,
                                             @Param("offset") long offset,
                                             @Param("size") long size);

    /** 聚合组数（ISBN+品相 去重后的组数，供分页 total） */
    @Select("""
            SELECT COUNT(*) FROM (
              SELECT 1 FROM book_item
              WHERE status IN ('IN_STOCK', 'LOCKED')
                AND (#{keyword} IS NULL OR isbn13 = #{keyword})
              GROUP BY isbn13, condition_grade
            ) t
            """)
    long aggregateGroupCount(@Param("keyword") String keyword);

    /**
     * 指定 ISBN 集合的库位分布（在库/锁定且有库位），按 (isbn, 品相, 库位码) 聚合。
     * 结果可能含本页外品相，调用方按 (isbn, grade) 匹配即可。
     */
    @Select("""
            <script>
            SELECT bi.isbn13 AS isbn13, bi.condition_grade AS conditionGrade,
                   l.code AS locationCode, COUNT(*) AS cnt
            FROM book_item bi
            JOIN location l ON l.id = bi.location_id
            WHERE bi.status IN ('IN_STOCK', 'LOCKED') AND bi.location_id IS NOT NULL
              AND bi.isbn13 IN
              <foreach collection='isbns' item='isbn' open='(' separator=',' close=')'>#{isbn}</foreach>
            GROUP BY bi.isbn13, bi.condition_grade, l.code
            ORDER BY l.code
            </script>
            """)
    List<Map<String, Object>> locationDist(@Param("isbns") List<String> isbns);
}
