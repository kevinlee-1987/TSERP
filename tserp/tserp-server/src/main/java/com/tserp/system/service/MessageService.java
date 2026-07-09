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

    /** 发布一条消息到消息中心（level: INFO/WARN/ERROR） */
    void publish(String level, String title, String detail);

    /**
     * 去重发布：同 title 在 withinHours 小时内已存在则跳过。
     *
     * @return true 新建，false 命中去重被跳过
     */
    boolean publishDeduped(String level, String title, String detail, int withinHours);
}
