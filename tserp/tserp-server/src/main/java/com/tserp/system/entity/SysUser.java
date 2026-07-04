package com.tserp.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 系统用户
 *
 * @author tserp
 */
@Data
@TableName("sys_user")
public class SysUser {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String username;

    private String passwordHash;

    private String realName;

    /** 逗号分隔角色码：ADMIN,SORTER,PICKER,LISTER,FINANCE */
    private String roleCodes;

    private Integer enabled;

    private LocalDateTime createdAt;
}
