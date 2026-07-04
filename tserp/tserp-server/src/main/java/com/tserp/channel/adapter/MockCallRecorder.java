package com.tserp.channel.adapter;

import lombok.Builder;
import lombok.Data;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.List;

/**
 * Mock 渠道调用留痕：验证防超卖联动/自动补货是否触达各渠道（联调与验收用）
 *
 * @author tserp
 */
@Component
public class MockCallRecorder {

    private static final int MAX = 200;

    private final Deque<MockCall> calls = new ArrayDeque<>();

    @Data
    @Builder
    public static class MockCall {
        private String channel;
        private String action;
        private String channelItemId;
        private String detail;
        private LocalDateTime at;
    }

    public synchronized void record(String channel, String action, String channelItemId, String detail) {
        if (calls.size() >= MAX) {
            calls.removeFirst();
        }
        calls.addLast(MockCall.builder()
                .channel(channel).action(action).channelItemId(channelItemId)
                .detail(detail).at(LocalDateTime.now())
                .build());
    }

    public synchronized List<MockCall> recent(int limit) {
        return calls.stream().skip(Math.max(0, calls.size() - limit)).toList();
    }
}
