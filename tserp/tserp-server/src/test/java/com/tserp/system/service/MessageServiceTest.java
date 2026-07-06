package com.tserp.system.service;

import com.tserp.system.entity.SysMessage;
import com.tserp.system.mapper.SysMessageMapper;
import com.tserp.system.service.impl.MessageServiceImpl;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 消息中心：发布与按 title+时间窗去重
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class MessageServiceTest {

    @Mock
    private SysMessageMapper messageMapper;

    private MessageServiceImpl service() {
        return new MessageServiceImpl(messageMapper);
    }

    @Test
    @DisplayName("去重发布: 窗口内无同 title → 新建返回 true, level/title/detail 落库")
    void publishDedupedInserts() {
        when(messageMapper.selectCount(any())).thenReturn(0L);

        boolean created = service().publishDeduped("WARN", "高价书 ISBN 978X", "详情", 24);

        assertTrue(created);
        ArgumentCaptor<SysMessage> captor = ArgumentCaptor.forClass(SysMessage.class);
        verify(messageMapper).insert(captor.capture());
        assertEquals("WARN", captor.getValue().getLevel());
        assertEquals("高价书 ISBN 978X", captor.getValue().getTitle());
        assertEquals(0, captor.getValue().getReadFlag());
    }

    @Test
    @DisplayName("去重发布: 窗口内已存在同 title → 跳过返回 false, 不落库")
    void publishDedupedSkips() {
        when(messageMapper.selectCount(any())).thenReturn(1L);

        boolean created = service().publishDeduped("WARN", "高价书 ISBN 978X", "详情", 24);

        assertFalse(created);
        verify(messageMapper, never()).insert(any(SysMessage.class));
    }
}
