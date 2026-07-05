package com.tserp.infra.alert;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

/**
 * 告警实现：ERROR 日志 + 落消息中心（sys_message），落库失败不影响主流程
 *
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class LogAlertService implements AlertService {

    private final com.tserp.system.mapper.SysMessageMapper messageMapper;

    @Override
    public void alert(String title, String detail) {
        log.error("[告警] {} | {}", title, detail);
        try {
            com.tserp.system.entity.SysMessage message = new com.tserp.system.entity.SysMessage();
            message.setTitle(title);
            message.setDetail(detail);
            message.setLevel("ERROR");
            message.setReadFlag(0);
            messageMapper.insert(message);
        } catch (Exception e) {
            log.warn("告警落消息中心失败: {}", e.getMessage());
        }
    }
}
