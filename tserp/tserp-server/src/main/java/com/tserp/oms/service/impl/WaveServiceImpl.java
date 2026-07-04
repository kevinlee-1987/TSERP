package com.tserp.oms.service.impl;

import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.wave.PickTaskVO;
import com.tserp.api.dto.wave.WaveVO;
import com.tserp.api.enums.OrderStatus;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.infra.alert.AlertService;
import com.tserp.oms.entity.Order;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.entity.PickTask;
import com.tserp.oms.entity.PickWave;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.oms.mapper.OrderMapper;
import com.tserp.oms.mapper.PickTaskMapper;
import com.tserp.oms.mapper.PickWaveMapper;
import com.tserp.oms.service.WaveService;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.LocationService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class WaveServiceImpl implements WaveService {

    private final PickWaveMapper waveMapper;
    private final PickTaskMapper taskMapper;
    private final OrderMapper orderMapper;
    private final OrderItemMapper orderItemMapper;
    private final BookItemService bookItemService;
    private final LocationService locationService;
    private final BookCatalogService catalogService;
    private final AlertService alertService;
    private final StringRedisTemplate redis;

    @Override
    @Transactional(rollbackFor = Exception.class)
    public WaveVO createWave(List<Long> orderIds) {
        if (orderIds == null || orderIds.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "请选择订单");
        }
        List<Order> orders = orderMapper.selectBatchIds(orderIds);
        if (orders.size() != orderIds.size()) {
            throw new BizException(ErrorCode.NOT_FOUND, "存在无效订单");
        }
        for (Order order : orders) {
            if (!OrderStatus.WAIT_SHIP.name().equals(order.getStatus())) {
                throw new BizException(ErrorCode.PARAM_ERROR,
                        "订单 " + order.getChannelOrderNo() + " 非待发货状态");
            }
        }
        Long inWave = taskMapper.selectCount(Wrappers.<PickTask>lambdaQuery()
                .in(PickTask::getOrderId, orderIds));
        if (inWave > 0) {
            throw new BizException(ErrorCode.PARAM_ERROR, "存在已加入其他波次的订单");
        }

        List<OrderItem> items = orderItemMapper.selectList(Wrappers.<OrderItem>lambdaQuery()
                .in(OrderItem::getOrderId, orderIds));
        if (items.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "所选订单没有可拣明细");
        }

        PickWave wave = new PickWave();
        wave.setWaveNo(nextWaveNo());
        wave.setStatus("CREATED");
        waveMapper.insert(wave);

        // 拣货路径：按库位编码升序（区-架-层 编码天然构成行走路径），未绑位排最后
        record TaskDraft(OrderItem item, BookItem book, String locationCode) {
        }
        List<TaskDraft> drafts = items.stream()
                .map(item -> {
                    BookItem book = bookItemService.findById(item.getBookItemId())
                            .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND,
                                    "订单明细的图书实例不存在: " + item.getBookItemId()));
                    String locationCode = locationService.codeOf(book.getLocationId()).orElse("~未绑位");
                    return new TaskDraft(item, book, locationCode);
                })
                .sorted(Comparator.comparing(TaskDraft::locationCode))
                .toList();

        int seq = 1;
        for (TaskDraft draft : drafts) {
            PickTask task = new PickTask();
            task.setWaveId(wave.getId());
            task.setOrderId(draft.item().getOrderId());
            task.setBookItemId(draft.book().getId());
            task.setLocationId(draft.book().getLocationId());
            task.setSeq(seq++);
            task.setStatus("PENDING");
            taskMapper.insert(task);
        }
        log.info("波次 {} 创建: {} 单 {} 册", wave.getWaveNo(), orderIds.size(), drafts.size());
        return toVO(wave, (long) drafts.size(), 0L, 0L);
    }

    @Override
    public PageVO<WaveVO> page(long current, long size, String status) {
        Page<PickWave> page = waveMapper.selectPage(new Page<>(current, size),
                Wrappers.<PickWave>lambdaQuery()
                        .eq(CharSequenceUtil.isNotBlank(status), PickWave::getStatus, status)
                        .orderByDesc(PickWave::getId));
        return new PageVO<>(page.getRecords().stream().map(this::withCounts).toList(),
                page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    public List<PickTaskVO> waveTasks(Long waveId) {
        return taskMapper.selectList(Wrappers.<PickTask>lambdaQuery()
                        .eq(PickTask::getWaveId, waveId)
                        .orderByAsc(PickTask::getSeq))
                .stream().map(this::toTaskVO).toList();
    }

    @Override
    public List<WaveVO> claimable() {
        return waveMapper.selectList(Wrappers.<PickWave>lambdaQuery()
                        .eq(PickWave::getStatus, "CREATED")
                        .orderByAsc(PickWave::getId))
                .stream().map(this::withCounts).toList();
    }

    @Override
    public WaveVO claim(Long waveId, Long pickerId) {
        PickWave wave = requireWave(waveId);
        if (!"CREATED".equals(wave.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "波次已被领取或已完成");
        }
        wave.setStatus("PICKING");
        wave.setPickerId(pickerId);
        waveMapper.updateById(wave);
        return withCounts(wave);
    }

    @Override
    public Optional<PickTaskVO> nextTask(Long waveId) {
        requireWave(waveId);
        PickTask task = taskMapper.selectOne(Wrappers.<PickTask>lambdaQuery()
                .eq(PickTask::getWaveId, waveId)
                .eq(PickTask::getStatus, "PENDING")
                .orderByAsc(PickTask::getSeq)
                .last("LIMIT 1"));
        return Optional.ofNullable(task).map(this::toTaskVO);
    }

    @Override
    public PickTaskVO confirm(Long taskId, String itemCode) {
        PickTask task = requireTask(taskId);
        if (!"PENDING".equals(task.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "任务已处理");
        }
        BookItem book = bookItemService.findById(task.getBookItemId())
                .orElseThrow(() -> new BizException(ErrorCode.NOT_FOUND, "图书实例不存在"));
        if (!book.getItemCode().equals(itemCode.trim())) {
            // AC: 错书扫描被拒
            throw new BizException(ErrorCode.PARAM_ERROR,
                    "错书！应拣 " + book.getItemCode() + "，实扫 " + itemCode);
        }
        task.setStatus("PICKED");
        taskMapper.updateById(task);
        finishWaveIfDone(task.getWaveId());
        return toTaskVO(task);
    }

    @Override
    public void reportLack(Long taskId, Long operatorId) {
        PickTask task = requireTask(taskId);
        if (!"PENDING".equals(task.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "任务已处理");
        }
        task.setStatus("LACK");
        taskMapper.updateById(task);

        // 挂起订单进异常队列 + 告警（盘点计划表 T5.4 落地后替换为正式盘点任务）
        Order order = orderMapper.selectById(task.getOrderId());
        if (order != null) {
            order.setStatus(OrderStatus.REFUNDING.name());
            orderMapper.updateById(order);
        }
        BookItem book = bookItemService.findById(task.getBookItemId()).orElse(null);
        alertService.alert("拣货缺书",
                String.format("波次任务 %d 图书码 %s 库位不见实物, 订单 %s 已挂起, 请安排盘点",
                        taskId, book == null ? "?" : book.getItemCode(),
                        order == null ? "?" : order.getChannelOrderNo()));
        finishWaveIfDone(task.getWaveId());
    }

    private void finishWaveIfDone(Long waveId) {
        Long pending = taskMapper.selectCount(Wrappers.<PickTask>lambdaQuery()
                .eq(PickTask::getWaveId, waveId)
                .eq(PickTask::getStatus, "PENDING"));
        if (pending == 0) {
            PickWave wave = waveMapper.selectById(waveId);
            wave.setStatus("DONE");
            waveMapper.updateById(wave);
            log.info("波次 {} 拣货完成", wave.getWaveNo());
        }
    }

    private PickWave requireWave(Long waveId) {
        PickWave wave = waveMapper.selectById(waveId);
        if (wave == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "波次不存在");
        }
        return wave;
    }

    private PickTask requireTask(Long taskId) {
        PickTask task = taskMapper.selectById(taskId);
        if (task == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "任务不存在");
        }
        return task;
    }

    private WaveVO withCounts(PickWave wave) {
        List<PickTask> tasks = taskMapper.selectList(Wrappers.<PickTask>lambdaQuery()
                .eq(PickTask::getWaveId, wave.getId()));
        Map<String, Long> byStatus = tasks.stream()
                .collect(Collectors.groupingBy(PickTask::getStatus, Collectors.counting()));
        return toVO(wave, (long) tasks.size(),
                byStatus.getOrDefault("PICKED", 0L), byStatus.getOrDefault("LACK", 0L));
    }

    private WaveVO toVO(PickWave wave, Long total, Long picked, Long lack) {
        return WaveVO.builder()
                .id(wave.getId()).waveNo(wave.getWaveNo()).pickerId(wave.getPickerId())
                .status(wave.getStatus())
                .totalTasks(total).pickedTasks(picked).lackTasks(lack)
                .createdAt(wave.getCreatedAt())
                .build();
    }

    private PickTaskVO toTaskVO(PickTask task) {
        BookItem book = bookItemService.findById(task.getBookItemId()).orElse(null);
        String itemCode = book == null ? null : book.getItemCode();
        Long remaining = taskMapper.selectCount(Wrappers.<PickTask>lambdaQuery()
                .eq(PickTask::getWaveId, task.getWaveId())
                .eq(PickTask::getStatus, "PENDING"));
        return PickTaskVO.builder()
                .id(task.getId()).waveId(task.getWaveId()).seq(task.getSeq())
                .locationCode(locationService.codeOf(task.getLocationId()).orElse(null))
                .title(book == null ? null
                        : catalogService.matchTitleOnly(book.getIsbn13()).orElse(book.getIsbn13()))
                .conditionGrade(book == null ? null : book.getConditionGrade())
                .itemCode(itemCode)
                .itemCodeSuffix(itemCode == null || itemCode.length() < 6
                        ? itemCode : itemCode.substring(itemCode.length() - 6))
                .status(task.getStatus())
                .remaining(remaining)
                .build();
    }

    private String nextWaveNo() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String key = "tserp:seq:wave:" + date;
        Long seq = redis.opsForValue().increment(key);
        redis.expire(key, Duration.ofHours(48));
        return "W" + date + String.format("%03d", seq);
    }
}
