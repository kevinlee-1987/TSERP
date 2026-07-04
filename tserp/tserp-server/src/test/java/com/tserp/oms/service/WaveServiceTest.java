package com.tserp.oms.service;

import com.tserp.api.dto.wave.WaveVO;
import com.tserp.api.enums.OrderStatus;
import com.tserp.catalog.service.BookCatalogService;
import com.tserp.common.exception.BizException;
import com.tserp.infra.alert.AlertService;
import com.tserp.oms.entity.Order;
import com.tserp.oms.entity.OrderItem;
import com.tserp.oms.entity.PickTask;
import com.tserp.oms.entity.PickWave;
import com.tserp.oms.mapper.OrderItemMapper;
import com.tserp.oms.mapper.OrderMapper;
import com.tserp.oms.mapper.PickTaskMapper;
import com.tserp.oms.mapper.PickWaveMapper;
import com.tserp.oms.service.impl.WaveServiceImpl;
import com.tserp.wms.entity.BookItem;
import com.tserp.wms.service.BookItemService;
import com.tserp.wms.service.LocationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.LongStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * T4.3 AC：3订单5册按库位路径生成任务；错书扫描被拒；缺书挂起订单
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class WaveServiceTest {

    @Mock
    private PickWaveMapper waveMapper;

    @Mock
    private PickTaskMapper taskMapper;

    @Mock
    private OrderMapper orderMapper;

    @Mock
    private OrderItemMapper orderItemMapper;

    @Mock
    private BookItemService bookItemService;

    @Mock
    private LocationService locationService;

    @Mock
    private BookCatalogService catalogService;

    @Mock
    private AlertService alertService;

    @Mock
    private StringRedisTemplate redis;

    @Mock
    private ValueOperations<String, String> valueOps;

    @InjectMocks
    private WaveServiceImpl waveService;

    @BeforeEach
    void setUp() {
        when(redis.opsForValue()).thenReturn(valueOps);
        when(valueOps.increment(anyString())).thenReturn(1L);
    }

    private Order waitShipOrder(long id) {
        Order order = new Order();
        order.setId(id);
        order.setChannelOrderNo("O" + id);
        order.setStatus(OrderStatus.WAIT_SHIP.name());
        return order;
    }

    private OrderItem orderItem(long orderId, long bookItemId) {
        OrderItem item = new OrderItem();
        item.setOrderId(orderId);
        item.setBookItemId(bookItemId);
        return item;
    }

    private BookItem book(long id, String code, Long locationId) {
        BookItem book = new BookItem();
        book.setId(id);
        book.setItemCode(code);
        book.setLocationId(locationId);
        book.setIsbn13("9787020002207");
        return book;
    }

    @Test
    @DisplayName("AC1: 3订单5册 → 5任务, seq 严格按库位编码升序(拣货路径)")
    void createWaveSortsByLocationPath() {
        List<Long> orderIds = List.of(1L, 2L, 3L);
        when(orderMapper.selectBatchIds(orderIds)).thenReturn(
                List.of(waitShipOrder(1), waitShipOrder(2), waitShipOrder(3)));
        when(taskMapper.selectCount(any())).thenReturn(0L);
        // 5册分布: B02(册11), A01(册12), C03(册13), A02(册14), B01(册15) → 路径 A01,A02,B01,B02,C03
        when(orderItemMapper.selectList(any())).thenReturn(List.of(
                orderItem(1, 11), orderItem(1, 12), orderItem(2, 13), orderItem(3, 14), orderItem(3, 15)));
        Map<Long, String> locations = Map.of(11L, "B02-01-01", 12L, "A01-01-01",
                13L, "C03-01-01", 14L, "A02-01-01", 15L, "B01-01-01");
        LongStream.rangeClosed(11, 15).forEach(id -> {
            when(bookItemService.findById(id)).thenReturn(Optional.of(book(id, "TS" + id, id * 10)));
            when(locationService.codeOf(id * 10)).thenReturn(Optional.of(locations.get(id)));
        });

        WaveVO wave = waveService.createWave(orderIds);

        assertEquals(5, wave.getTotalTasks());
        ArgumentCaptor<PickTask> captor = ArgumentCaptor.forClass(PickTask.class);
        verify(taskMapper, org.mockito.Mockito.times(5)).insert(captor.capture());
        List<PickTask> tasks = captor.getAllValues();
        // seq1..5 对应库位 A01 < A02 < B01 < B02 < C03 → 册 12,14,15,11,13
        assertEquals(List.of(12L, 14L, 15L, 11L, 13L),
                tasks.stream().map(PickTask::getBookItemId).toList());
        assertEquals(List.of(1, 2, 3, 4, 5),
                tasks.stream().map(PickTask::getSeq).toList());
    }

    @Test
    @DisplayName("非待发货订单 / 已在波次中的订单 → 拒绝创建")
    void createWaveValidations() {
        Order shipped = waitShipOrder(1);
        shipped.setStatus(OrderStatus.SHIPPED.name());
        when(orderMapper.selectBatchIds(List.of(1L))).thenReturn(List.of(shipped));
        assertThrows(BizException.class, () -> waveService.createWave(List.of(1L)));

        when(orderMapper.selectBatchIds(List.of(2L))).thenReturn(List.of(waitShipOrder(2)));
        when(taskMapper.selectCount(any())).thenReturn(1L);
        assertThrows(BizException.class, () -> waveService.createWave(List.of(2L)));
    }

    private PickTask pendingTask(long id, long waveId, long bookItemId) {
        PickTask task = new PickTask();
        task.setId(id);
        task.setWaveId(waveId);
        task.setOrderId(9L);
        task.setBookItemId(bookItemId);
        task.setStatus("PENDING");
        return task;
    }

    @Test
    @DisplayName("AC2: 错书扫描被拒, 任务保持 PENDING")
    void wrongItemCodeRejected() {
        when(taskMapper.selectById(1L)).thenReturn(pendingTask(1, 5, 11));
        when(bookItemService.findById(11L)).thenReturn(Optional.of(book(11, "TS-RIGHT", null)));

        BizException e = assertThrows(BizException.class,
                () -> waveService.confirm(1L, "TS-WRONG"));
        org.junit.jupiter.api.Assertions.assertTrue(e.getMessage().contains("错书"));
        verify(taskMapper, never()).updateById(any(PickTask.class));
    }

    @Test
    @DisplayName("正确扫码 → PICKED; 最后一件完成后波次 DONE")
    void correctScanPicksAndFinishesWave() {
        when(taskMapper.selectById(1L)).thenReturn(pendingTask(1, 5, 11));
        when(bookItemService.findById(11L)).thenReturn(Optional.of(book(11, "TS-RIGHT", null)));
        when(taskMapper.selectCount(any())).thenReturn(0L);   // 无剩余 PENDING
        PickWave wave = new PickWave();
        wave.setId(5L);
        wave.setWaveNo("W1");
        wave.setStatus("PICKING");
        when(waveMapper.selectById(5L)).thenReturn(wave);
        when(taskMapper.selectList(any())).thenReturn(List.of());

        waveService.confirm(1L, "TS-RIGHT");

        ArgumentCaptor<PickTask> taskCaptor = ArgumentCaptor.forClass(PickTask.class);
        verify(taskMapper).updateById(taskCaptor.capture());
        assertEquals("PICKED", taskCaptor.getValue().getStatus());
        ArgumentCaptor<PickWave> waveCaptor = ArgumentCaptor.forClass(PickWave.class);
        verify(waveMapper).updateById(waveCaptor.capture());
        assertEquals("DONE", waveCaptor.getValue().getStatus());
    }

    @Test
    @DisplayName("缺书上报 → 任务 LACK + 订单挂起 REFUNDING + 告警")
    void lackSuspendsOrderAndAlerts() {
        when(taskMapper.selectById(1L)).thenReturn(pendingTask(1, 5, 11));
        when(bookItemService.findById(11L)).thenReturn(Optional.of(book(11, "TS-11", null)));
        when(orderMapper.selectById(9L)).thenReturn(waitShipOrder(9));
        when(taskMapper.selectCount(any())).thenReturn(1L);   // 波次还有其他任务

        waveService.reportLack(1L, 99L);

        ArgumentCaptor<PickTask> taskCaptor = ArgumentCaptor.forClass(PickTask.class);
        verify(taskMapper).updateById(taskCaptor.capture());
        assertEquals("LACK", taskCaptor.getValue().getStatus());
        ArgumentCaptor<Order> orderCaptor = ArgumentCaptor.forClass(Order.class);
        verify(orderMapper).updateById(orderCaptor.capture());
        assertEquals(OrderStatus.REFUNDING.name(), orderCaptor.getValue().getStatus());
        verify(alertService).alert(anyString(), anyString());
    }
}
