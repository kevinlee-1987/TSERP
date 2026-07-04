package com.tserp.catalog.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableLogic;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 书目（ISBN 维度）
 *
 * @author tserp
 */
@Data
@TableName("book_catalog")
public class BookCatalog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String isbn13;
    private String title;
    private String subtitle;
    private String author;
    private String translator;
    private String publisher;
    private String edition;
    private String impression;
    private Integer pubYear;
    private String format;
    private String binding;
    private Integer pages;
    private BigDecimal origPrice;
    private String coverUrl;
    private String summary;

    /** kongfz/juhe/manual/ai */
    private String source;

    /** normal/pending/blacklist */
    private String status;

    private LocalDateTime createdAt;
    private LocalDateTime updatedAt;

    @TableLogic
    private Integer deleted;
}
