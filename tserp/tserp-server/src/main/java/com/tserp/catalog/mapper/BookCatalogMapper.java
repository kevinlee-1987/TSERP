package com.tserp.catalog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.catalog.dto.OlBookRow;
import com.tserp.catalog.entity.BookCatalog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

import java.util.List;

/**
 * @author tserp
 */
public interface BookCatalogMapper extends BaseMapper<BookCatalog> {

    /** 批量插入（大文件导入用，一条 SQL 一批） */
    @Insert("""
            <script>
            INSERT INTO book_catalog (isbn13, title, author, publisher, pub_year, source, status)
            VALUES
            <foreach collection='list' item='c' separator=','>
              (#{c.isbn13}, #{c.title}, #{c.author}, #{c.publisher}, #{c.pubYear}, #{c.source}, #{c.status})
            </foreach>
            </script>
            """)
    int insertBatch(@Param("list") List<BookCatalog> list);

    /**
     * Open Library 书目回填（fill-if-blank）：只填空缺/占位字段，不覆盖 Juhe/孔网/人工已有值。
     * 仅更新已存在的 ISBN 行；书名占位(空/???/待补全/待建档)才用 OL 书名覆盖。source=import 的转标 openlibrary。
     */
    @Update("""
            UPDATE book_catalog SET
              title = CASE WHEN #{r.title} IS NOT NULL AND #{r.title} <> ''
                             AND (title IS NULL OR title='' OR title='???'
                                  OR title LIKE '%待补全%' OR title LIKE '%待建档%')
                        THEN #{r.title} ELSE title END,
              author = CASE WHEN (author IS NULL OR author='') AND #{r.author} IS NOT NULL AND #{r.author} <> ''
                        THEN #{r.author} ELSE author END,
              publisher = CASE WHEN (publisher IS NULL OR publisher='') AND #{r.publisher} IS NOT NULL AND #{r.publisher} <> ''
                        THEN #{r.publisher} ELSE publisher END,
              pub_year = CASE WHEN pub_year IS NULL THEN #{r.pubYear} ELSE pub_year END,
              pages = CASE WHEN pages IS NULL THEN #{r.pages} ELSE pages END,
              cover_url = CASE WHEN (cover_url IS NULL OR cover_url='') AND #{r.coverUrl} IS NOT NULL AND #{r.coverUrl} <> ''
                        THEN #{r.coverUrl} ELSE cover_url END,
              source = CASE WHEN source='import' THEN 'openlibrary' ELSE source END
            WHERE isbn13 = #{r.isbn13}
            """)
    int enrichBlankFromOl(@Param("r") OlBookRow r);
}
