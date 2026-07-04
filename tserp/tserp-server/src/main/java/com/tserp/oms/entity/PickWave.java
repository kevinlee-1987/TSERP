package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 拣货波次
 *
 * @author tserp
 */
@Data
@TableName("pick_wave")
public class PickWave {

    @TableId(type = IdType.AUTO)
    private Long id;

    /** W + yyyyMMdd + 3位流水 */
    private String waveNo;

    private Long pickerId;

    /** CREATED/PICKING/DONE */
    private String status;

    private LocalDateTime createdAt;
}
