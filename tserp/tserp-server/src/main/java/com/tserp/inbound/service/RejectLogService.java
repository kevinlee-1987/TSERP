package com.tserp.inbound.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.inbound.RejectLogVO;
import com.tserp.inbound.entity.RejectLog;

/**
 * 分拣打回/报废台账。
 *
 * @author tserp
 */
public interface RejectLogService {

    /** 记录一条打回/报废决策（request_id 幂等）。 */
    void record(RejectLog log);

    /** 台账分页（可按 ISBN/决定过滤）。 */
    PageVO<RejectLogVO> ledger(long current, long size, String isbn, String decision);
}
