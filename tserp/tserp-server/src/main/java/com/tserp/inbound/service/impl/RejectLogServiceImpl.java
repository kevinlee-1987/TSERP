package com.tserp.inbound.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.inbound.RejectLogVO;
import com.tserp.inbound.entity.RejectLog;
import com.tserp.inbound.mapper.RejectLogMapper;
import com.tserp.inbound.service.RejectLogService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class RejectLogServiceImpl implements RejectLogService {

    private final RejectLogMapper rejectLogMapper;

    @Override
    public void record(RejectLog log) {
        rejectLogMapper.insertIgnore(log);
    }

    @Override
    public PageVO<RejectLogVO> ledger(long current, long size, String isbn, String decision) {
        IPage<RejectLogVO> page = rejectLogMapper.pageLedger(new Page<>(current, size), isbn, decision);
        return new PageVO<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }
}
