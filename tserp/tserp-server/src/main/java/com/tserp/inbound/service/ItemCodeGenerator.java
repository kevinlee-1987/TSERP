package com.tserp.inbound.service;

import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;

/**
 * 图书实例码生成：前缀 + yyMMdd + 6位流水（Code128）。
 * Redis INCR/INCRBY 原子发号，天然并发安全（AC：并发100线程无重码）。
 *
 * @author tserp
 */
@Component
@RequiredArgsConstructor
public class ItemCodeGenerator {

    private static final DateTimeFormatter DATE_FMT = DateTimeFormatter.ofPattern("yyMMdd");

    private final StringRedisTemplate redis;

    @Value("${tserp.item-code-prefix:TS}")
    private String prefix;

    public String next() {
        String date = LocalDate.now().format(DATE_FMT);
        long seq = increment(date, 1);
        return format(date, seq);
    }

    /**
     * 号段预取（04 文档 B4 离线盲收）：一次取 count 个连续号，PDA 本地留存离线时使用
     */
    public List<String> nextSegment(int count) {
        String date = LocalDate.now().format(DATE_FMT);
        long end = increment(date, count);
        List<String> codes = new ArrayList<>(count);
        for (long seq = end - count + 1; seq <= end; seq++) {
            codes.add(format(date, seq));
        }
        return codes;
    }

    private long increment(String date, int delta) {
        String key = "tserp:seq:item:" + date;
        Long value = redis.opsForValue().increment(key, delta);
        redis.expire(key, Duration.ofHours(48));
        return value == null ? 0 : value;
    }

    private String format(String date, long seq) {
        return prefix + date + String.format("%06d", seq);
    }
}
