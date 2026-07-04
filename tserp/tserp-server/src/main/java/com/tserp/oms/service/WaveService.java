package com.tserp.oms.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wave.PickTaskVO;
import com.tserp.api.dto.wave.WaveVO;

import java.util.List;
import java.util.Optional;

/**
 * 波次拣货（03 文档 3.3/5.2）
 *
 * @author tserp
 */
public interface WaveService {

    /**
     * 创建波次：勾选待发货订单 → 每册一任务，seq 按库位编码升序（拣货路径）。
     * 已在活跃波次中的订单不可重复创建。
     */
    WaveVO createWave(List<Long> orderIds);

    PageVO<WaveVO> page(long current, long size, String status);

    List<PickTaskVO> waveTasks(Long waveId);

    /** PDA 可领取波次列表（CREATED） */
    List<WaveVO> claimable();

    /** PDA 领取波次：CREATED → PICKING, 绑定拣货员 */
    WaveVO claim(Long waveId, Long pickerId);

    /** 下一个待拣任务（按 seq）；empty=波次拣完 */
    Optional<PickTaskVO> nextTask(Long waveId);

    /**
     * 扫码核对：itemCode 必须与任务绑定册一致，否则拒绝（错书红屏）。
     * 全部任务终态后波次自动 DONE。
     */
    PickTaskVO confirm(Long taskId, String itemCode);

    /**
     * 缺书上报：任务 LACK + 挂起订单(REFUNDING 异常队列) + 告警登记盘点。
     * TODO(BIZ): DDL 暂无盘点计划表，正式盘点任务落库随 T5.4 盘点体系实现。
     */
    void reportLack(Long taskId, Long operatorId);
}
