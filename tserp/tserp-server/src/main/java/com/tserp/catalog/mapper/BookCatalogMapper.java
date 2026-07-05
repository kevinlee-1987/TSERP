package com.tserp.catalog.mapper;

import com.baomidou.mybatisplus.core.mapper.BaseMapper;
import com.tserp.catalog.entity.BookCatalog;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Param;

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
}
