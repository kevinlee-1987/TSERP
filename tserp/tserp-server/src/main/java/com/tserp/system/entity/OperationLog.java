package com.tserp.system.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 操作日志（编码规范7：入库/改价/上下架/发货等关键动作留痕）
 *
 * @author tserp
 */
@Data
@TableName("operation_log")
public class OperationLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long userId;
    private String module;
    private String action;

    /** JSON 详情 */
    private String detail;

    private LocalDateTime createdAt;
}
