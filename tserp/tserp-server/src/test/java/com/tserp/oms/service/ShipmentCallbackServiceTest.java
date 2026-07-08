package com.tserp.oms.service;

import com.tserp.channel.adapter.spi.LogisticsAdapter;
import com.tserp.channel.service.ChannelGateway;
import com.tserp.infra.alert.AlertService;
import com.tserp.oms.entity.ShipmentCallback;
import com.tserp.oms.mapper.ShipmentCallbackMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 发货回传补传：失败入队、自动重试(退避/成功/耗尽转FAILED告警)、人工补传。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class ShipmentCallbackServiceTest {

    @Mock
    private ShipmentCallbackMapper mapper;
    @Mock
    private ChannelGateway channelGateway;
    @Mock
    private AlertService alertService;
    @Mock
    private LogisticsAdapter logistics;

    @InjectMocks
    private ShipmentCallbackService service;

    private ShipmentCallback cb(String status, int attempts) {
        ShipmentCallback c = new ShipmentCallback();
        c.setId(1L);
        c.setOrderId(1L);
        c.setChannel("PDD");
        c.setChannelOrderNo("O-1");
        c.setCarrier("中通");
        c.setTrackingNo("ZT1");
        c.setStatus(status);
        c.setAttempts(attempts);
        return c;
    }

    @Test
    @DisplayName("回传失败 → upsert PENDING(attempts=1, 有下次重试时间) + 告警")
    void recordFailureEnqueues() {
        service.recordFailure(1L, "PDD", "O-1", "中通", "ZT1", "timeout");

        ArgumentCaptor<ShipmentCallback> captor = ArgumentCaptor.forClass(ShipmentCallback.class);
        verify(mapper).upsert(captor.capture());
        ShipmentCallback c = captor.getValue();
        assertEquals("PENDING", c.getStatus());
        assertEquals(1, c.getAttempts());
        assertNotNull(c.getNextRetryAt());
        verify(alertService).alert(anyString(), anyString());
    }

    @Test
    @DisplayName("自动重试成功 → 标 SUCCESS, 回传一次")
    void retryDueSuccess() {
        when(mapper.findDue(any(), anyInt())).thenReturn(List.of(cb("PENDING", 1)));
        when(channelGateway.logistics("PDD")).thenReturn(logistics);

        int ok = service.retryDue();

        assertEquals(1, ok);
        verify(logistics).pushShipment("O-1", "中通", "ZT1");
        ArgumentCaptor<ShipmentCallback> captor = ArgumentCaptor.forClass(ShipmentCallback.class);
        verify(mapper).updateById(captor.capture());
        assertEquals("SUCCESS", captor.getValue().getStatus());
    }

    @Test
    @DisplayName("自动重试失败(未耗尽) → attempts+1 保持 PENDING 退避, 不告警")
    void retryDueFailBackoff() {
        when(mapper.findDue(any(), anyInt())).thenReturn(List.of(cb("PENDING", 1)));
        when(channelGateway.logistics("PDD")).thenReturn(logistics);
        doThrow(new RuntimeException("still down")).when(logistics).pushShipment(anyString(), anyString(), anyString());

        int ok = service.retryDue();

        assertEquals(0, ok);
        ArgumentCaptor<ShipmentCallback> captor = ArgumentCaptor.forClass(ShipmentCallback.class);
        verify(mapper).updateById(captor.capture());
        assertEquals("PENDING", captor.getValue().getStatus());
        assertEquals(2, captor.getValue().getAttempts());
        assertNotNull(captor.getValue().getNextRetryAt());
        verify(alertService, never()).alert(anyString(), anyString());
    }

    @Test
    @DisplayName("重试耗尽(第5次仍败) → 转 FAILED + 告警")
    void retryDueExhaustedFails() {
        when(mapper.findDue(any(), anyInt())).thenReturn(List.of(cb("PENDING", 4)));
        when(channelGateway.logistics("PDD")).thenReturn(logistics);
        doThrow(new RuntimeException("dead")).when(logistics).pushShipment(anyString(), anyString(), anyString());

        service.retryDue();

        ArgumentCaptor<ShipmentCallback> captor = ArgumentCaptor.forClass(ShipmentCallback.class);
        verify(mapper).updateById(captor.capture());
        assertEquals("FAILED", captor.getValue().getStatus());
        assertEquals(5, captor.getValue().getAttempts());
        verify(alertService).alert(eq("发货补传多次失败转人工"), anyString());
    }

    @Test
    @DisplayName("人工补传已 FAILED 的 → 重新尝试, 成功标 SUCCESS")
    void retryOneRevivesFailed() {
        when(mapper.selectById(1L)).thenReturn(cb("FAILED", 5));
        when(channelGateway.logistics("PDD")).thenReturn(logistics);

        service.retryOne(1L);

        verify(logistics).pushShipment("O-1", "中通", "ZT1");
        ArgumentCaptor<ShipmentCallback> captor = ArgumentCaptor.forClass(ShipmentCallback.class);
        verify(mapper).updateById(captor.capture());
        assertEquals("SUCCESS", captor.getValue().getStatus());
    }
}
