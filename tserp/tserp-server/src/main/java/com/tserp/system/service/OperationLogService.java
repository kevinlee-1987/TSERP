package com.tserp.system.service;

import com.tserp.api.dto.PageVO;
import com.tserp.system.entity.OperationLog;

/**
 * 操作日志（编码规范7）
 *
 * @author tserp
 */
public interface OperationLogService {

    /** 记录关键动作（异常自吞，不影响主流程） */
    void record(Long userId, String module, String action, String detailJson);

    PageVO<OperationLog> page(long current, long size, String module);
}
