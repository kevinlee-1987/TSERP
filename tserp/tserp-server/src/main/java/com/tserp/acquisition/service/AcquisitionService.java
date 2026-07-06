package com.tserp.acquisition.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.acquisition.AcquisitionIndexRow;
import com.tserp.api.dto.acquisition.AcquisitionLedgerVO;
import com.tserp.api.dto.acquisition.AcquisitionLogReq;
import com.tserp.api.dto.acquisition.AcquisitionLogResult;
import com.tserp.api.dto.pricing.PricingRuleDTO;

import java.util.List;

/**
 * 收书现场评估（A4）：离线索引下发 + 台账入账/查询。
 *
 * @author tserp
 */
public interface AcquisitionService {

    /** 离线评估索引增量：since=快照时间游标(epoch 毫秒，0=全量)，limit 单批上限。 */
    List<AcquisitionIndexRow> indexDelta(long sinceEpochMillis, int limit);

    /** 定价规则下发（PDA 端离线按此算 收/不收/建议价）。 */
    List<PricingRuleDTO> rules();

    /** 收书台账批量入账（离线队列上传，request_id 幂等）。 */
    AcquisitionLogResult log(AcquisitionLogReq req, long buyerId);

    /** 台账分页查询（Admin）。 */
    PageVO<AcquisitionLedgerVO> ledger(long current, long size, String isbn, Long buyerId, String decision);
}
