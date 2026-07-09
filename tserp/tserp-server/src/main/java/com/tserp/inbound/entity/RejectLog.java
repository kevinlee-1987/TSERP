package com.tserp.inbound.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 分拣打回/报废台账：decision≠IN 的分拣决策留痕（不产 book_item）。
 *
 * @author tserp
 */
@Data
@TableName("reject_log")
public class RejectLog {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String requestId;
    private String isbn13;
    private String grade;
    /** REJECT 打回 / SCRAP 报废 */
    private String decision;
    private String defectTags;
    private Long batchId;
    private Long operatorId;
    private LocalDateTime createdAt;
}
