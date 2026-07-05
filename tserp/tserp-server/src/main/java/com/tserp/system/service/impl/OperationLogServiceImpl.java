package com.tserp.system.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.system.entity.OperationLog;
import com.tserp.system.mapper.OperationLogMapper;
import com.tserp.system.service.OperationLogService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class OperationLogServiceImpl implements OperationLogService {

    private final OperationLogMapper logMapper;

    @Override
    public void record(Long userId, String module, String action, String detailJson) {
        try {
            OperationLog entry = new OperationLog();
            entry.setUserId(userId);
            entry.setModule(module);
            entry.setAction(action);
            entry.setDetail(detailJson);
            logMapper.insert(entry);
        } catch (Exception e) {
            log.warn("操作日志写入失败 {}/{}: {}", module, action, e.getMessage());
        }
    }

    @Override
    public PageVO<OperationLog> page(long current, long size, String module) {
        Page<OperationLog> page = logMapper.selectPage(new Page<>(current, size),
                Wrappers.<OperationLog>lambdaQuery()
                        .eq(CharSequenceUtil.isNotBlank(module), OperationLog::getModule, module)
                        .orderByDesc(OperationLog::getId));
        return new PageVO<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }
}
