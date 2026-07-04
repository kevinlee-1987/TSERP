package com.tserp.oms.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

/**
 * 拣货任务（一册一任务，seq 按库位路径排序）
 *
 * @author tserp
 */
@Data
@TableName("pick_task")
public class PickTask {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long waveId;
    private Long orderId;
    private Long bookItemId;
    private Long locationId;

    /** 按库位编码升序的拣货路径序号 */
    private Integer seq;

    /** PENDING/PICKED/LACK */
    private String status;
}
