package com.tserp.product.image;

import jakarta.annotation.PostConstruct;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.connection.stream.Consumer;
import org.springframework.data.redis.connection.stream.MapRecord;
import org.springframework.data.redis.connection.stream.ReadOffset;
import org.springframework.data.redis.connection.stream.StreamOffset;
import org.springframework.data.redis.connection.stream.StreamReadOptions;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.util.Arrays;
import java.util.List;
import java.util.Map;

/**
 * IMAGE_TASK 消费端（03 文档 6.6，与 stock-sync 相同的消费组模式）
 *
 * @author tserp
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class ImageTaskConsumer {

    private static final String GROUP = "tserp-image";
    private static final String CONSUMER = "server-1";

    private final StringRedisTemplate redis;
    private final ImageTaskService imageTaskService;

    @PostConstruct
    public void initGroup() {
        try {
            redis.opsForStream().createGroup(ImageTaskServiceImpl.STREAM_KEY, ReadOffset.from("0"), GROUP);
        } catch (Exception e) {
            // 组已存在
        }
    }

    @Scheduled(fixedDelayString = "${tserp.image.consume-interval-ms:500}")
    public void consume() {
        List<MapRecord<String, Object, Object>> records = redis.opsForStream().read(
                Consumer.from(GROUP, CONSUMER),
                StreamReadOptions.empty().count(3),
                StreamOffset.create(ImageTaskServiceImpl.STREAM_KEY, ReadOffset.lastConsumed()));
        if (records == null || records.isEmpty()) {
            return;
        }
        for (MapRecord<String, Object, Object> record : records) {
            Map<Object, Object> fields = record.getValue();
            try {
                Object targetType = fields.get("targetType");
                // 兼容旧消息（只有 listingId）
                String type = targetType != null ? String.valueOf(targetType) : ImageTaskServiceImpl.TARGET_LISTING;
                Object targetId = fields.getOrDefault("targetId", fields.get("listingId"));
                imageTaskService.handleTask(
                        String.valueOf(fields.get("taskId")),
                        type,
                        Long.valueOf(String.valueOf(targetId)),
                        Arrays.asList(String.valueOf(fields.get("keys")).split(",")));
            } catch (Exception e) {
                log.error("图片任务消费异常 {}: {}", fields, e.getMessage());
            } finally {
                // 任务级失败已写入任务状态(FAILED)，事件不重放
                redis.opsForStream().acknowledge(ImageTaskServiceImpl.STREAM_KEY, GROUP, record.getId());
            }
        }
    }
}
