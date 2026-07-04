package com.tserp.wms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 库区
 *
 * @author tserp
 */
@Data
@TableName("storage_area")
public class StorageArea {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String code;
    private String name;

    /** SHELF/TEMP/AFTER_SALE/SCRAP */
    private String type;
}
