package com.tserp.system.service;

import com.tserp.api.dto.PageVO;
import com.tserp.system.entity.SysMessage;

/**
 * 消息中心
 *
 * @author tserp
 */
public interface MessageService {

    PageVO<SysMessage> page(long current, long size, Boolean unreadOnly);

    long unreadCount();

    void markRead(Long id);

    void markAllRead();
}
