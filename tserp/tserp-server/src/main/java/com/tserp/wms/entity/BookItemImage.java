package com.tserp.wms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 图书实例实拍图（一书一码 ↔ 一书一拍）。绑 book_item，不绑 listing。
 *
 * @author tserp
 */
@Data
@TableName("book_item_image")
public class BookItemImage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long itemId;
    /** 原图存储 key（可回溯重处理） */
    private String origKey;
    /** 优化后（渠道规格）图 URL */
    private String url;
    private Integer sort;
    /** 1=主图 */
    private Integer isMain;
    private LocalDateTime createdAt;
}
