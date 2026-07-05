package com.tserp.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 消息中心
 *
 * @author tserp
 */
@Data
@TableName("sys_message")
public class SysMessage {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;
    private String detail;

    /** INFO/WARN/ERROR */
    private String level;

    private Integer readFlag;
    private LocalDateTime createdAt;
}
