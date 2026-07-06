package com.tserp.system.service.impl;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.system.entity.SysMessage;
import com.tserp.system.mapper.SysMessageMapper;
import com.tserp.system.service.MessageService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class MessageServiceImpl implements MessageService {

    private final SysMessageMapper messageMapper;

    @Override
    public PageVO<SysMessage> page(long current, long size, Boolean unreadOnly) {
        Page<SysMessage> page = messageMapper.selectPage(new Page<>(current, size),
                Wrappers.<SysMessage>lambdaQuery()
                        .eq(Boolean.TRUE.equals(unreadOnly), SysMessage::getReadFlag, 0)
                        .orderByDesc(SysMessage::getId));
        return new PageVO<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public long unreadCount() {
        return messageMapper.selectCount(
                Wrappers.<SysMessage>lambdaQuery().eq(SysMessage::getReadFlag, 0));
    }

    @Override
    public void markRead(Long id) {
        messageMapper.update(null, Wrappers.<SysMessage>lambdaUpdate()
                .set(SysMessage::getReadFlag, 1)
                .eq(SysMessage::getId, id));
    }

    @Override
    public void markAllRead() {
        messageMapper.update(null, Wrappers.<SysMessage>lambdaUpdate()
                .set(SysMessage::getReadFlag, 1)
                .eq(SysMessage::getReadFlag, 0));
    }

    @Override
    public void publish(String level, String title, String detail) {
        SysMessage msg = new SysMessage();
        msg.setLevel(level);
        msg.setTitle(title);
        msg.setDetail(detail);
        msg.setReadFlag(0);
        messageMapper.insert(msg);
    }

    @Override
    public boolean publishDeduped(String level, String title, String detail, int withinHours) {
        long exists = messageMapper.selectCount(Wrappers.<SysMessage>lambdaQuery()
                .eq(SysMessage::getTitle, title)
                .ge(SysMessage::getCreatedAt, LocalDateTime.now().minusHours(withinHours)));
        if (exists > 0) {
            return false;
        }
        publish(level, title, detail);
        return true;
    }
}
