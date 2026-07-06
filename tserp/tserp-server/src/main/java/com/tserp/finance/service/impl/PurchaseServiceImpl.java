package com.tserp.finance.service.impl;

import cn.hutool.core.bean.BeanUtil;
import cn.hutool.core.text.CharSequenceUtil;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.purchase.PurchaseBatchCreateRequest;
import com.tserp.api.dto.purchase.PurchaseBatchVO;
import com.tserp.api.dto.purchase.SupplierDTO;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.finance.entity.PurchaseBatch;
import com.tserp.finance.entity.Supplier;
import com.tserp.finance.mapper.PurchaseBatchMapper;
import com.tserp.finance.mapper.SupplierMapper;
import com.tserp.finance.service.PurchaseService;
import com.tserp.wms.service.StockQueryService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class PurchaseServiceImpl implements PurchaseService {

    private final SupplierMapper supplierMapper;
    private final PurchaseBatchMapper batchMapper;
    private final StockQueryService stockQueryService;
    private final StringRedisTemplate redis;
    private final com.tserp.system.service.OperationLogService operationLogService;

    @Override
    public List<SupplierDTO> supplierList() {
        return supplierMapper.selectList(Wrappers.<Supplier>lambdaQuery().orderByAsc(Supplier::getId))
                .stream().map(s -> BeanUtil.copyProperties(s, SupplierDTO.class)).toList();
    }

    @Override
    public Long supplierSave(SupplierDTO dto) {
        Supplier entity = BeanUtil.copyProperties(dto, Supplier.class);
        if (dto.getId() == null) {
            supplierMapper.insert(entity);
        } else {
            if (supplierMapper.selectById(dto.getId()) == null) {
                throw new BizException(ErrorCode.NOT_FOUND, "供应商不存在");
            }
            supplierMapper.updateById(entity);
        }
        return entity.getId();
    }

    @Override
    public void supplierDelete(Long id) {
        supplierMapper.deleteById(id);
    }

    @Override
    public PurchaseBatchVO batchCreate(PurchaseBatchCreateRequest req) {
        if (req.getSupplierId() != null && supplierMapper.selectById(req.getSupplierId()) == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "供应商不存在");
        }
        PurchaseBatch batch = new PurchaseBatch();
        batch.setBatchNo(nextBatchNo());
        batch.setSupplierId(req.getSupplierId());
        batch.setTotalWeight(req.getTotalWeight());
        batch.setExpectQty(req.getExpectQty());
        batch.setActualQty(0);
        batch.setTotalCost(req.getTotalCost());
        batch.setStatus("receiving");
        batch.setReceivedAt(LocalDateTime.now());
        batchMapper.insert(batch);
        return toVO(batch, Map.of());
    }

    @Override
    public PageVO<PurchaseBatchVO> batchPage(long current, long size, String status) {
        Page<PurchaseBatch> page = batchMapper.selectPage(new Page<>(current, size),
                Wrappers.<PurchaseBatch>lambdaQuery()
                        .eq(CharSequenceUtil.isNotBlank(status), PurchaseBatch::getStatus, status)
                        .orderByDesc(PurchaseBatch::getId));
        Map<Long, String> supplierNames = supplierMapper.selectList(null).stream()
                .collect(Collectors.toMap(Supplier::getId, Supplier::getName));
        List<PurchaseBatchVO> vos = page.getRecords().stream().map(b -> toVO(b, supplierNames)).toList();
        // 批次孔网估值聚合：Σ ref_price + 册数
        Map<Long, com.tserp.api.dto.purchase.BatchValueStat> stats = stockQueryService
                .aggregateByBatch(vos.stream().map(PurchaseBatchVO::getId).toList()).stream()
                .collect(Collectors.toMap(com.tserp.api.dto.purchase.BatchValueStat::getBatchId, s -> s));
        vos.forEach(v -> {
            com.tserp.api.dto.purchase.BatchValueStat s = stats.get(v.getId());
            v.setItemCount(s == null ? 0 : s.getItemCount());
            v.setEstValue(s == null ? java.math.BigDecimal.ZERO : s.getEstValue());
        });
        return new PageVO<>(vos, page.getTotal(), page.getCurrent(), page.getSize());
    }

    @Override
    @Transactional(rollbackFor = Exception.class)
    public int batchClose(Long batchId) {
        PurchaseBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "批次不存在");
        }
        if (!"receiving".equals(batch.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "批次已结批，不能重复操作");
        }

        List<Long> itemIds = stockQueryService.listItemIdsByBatch(batchId);
        if (itemIds.isEmpty()) {
            throw new BizException(ErrorCode.PARAM_ERROR, "批次内没有入库册，无法结批");
        }

        int qty = itemIds.size();
        BigDecimal total = batch.getTotalCost();
        // 单册分摊保留2位（向下取整避免溢出），差额全部记末件，保证 Σ==total
        BigDecimal perItem = total.divide(BigDecimal.valueOf(qty), 2, RoundingMode.DOWN);
        BigDecimal lastItem = total.subtract(perItem.multiply(BigDecimal.valueOf(qty - 1L)));

        if (qty > 1) {
            stockQueryService.updateCostAllocated(itemIds.subList(0, qty - 1), perItem);
        }
        stockQueryService.updateCostAllocated(List.of(itemIds.get(qty - 1)), lastItem);

        batch.setActualQty(qty);
        batch.setUnitCost(total.divide(BigDecimal.valueOf(qty), 4, RoundingMode.HALF_UP));
        batch.setStatus("closed");
        batchMapper.updateById(batch);
        operationLogService.record(null, "finance", "batchClose",
                cn.hutool.json.JSONUtil.toJsonStr(Map.of("batchNo", batch.getBatchNo(),
                        "qty", qty, "totalCost", total, "unitCost", batch.getUnitCost())));
        log.info("批次 {} 结批: {} 册, 单册 {}, 末件 {}", batch.getBatchNo(), qty, perItem, lastItem);
        return qty;
    }

    @Override
    public void increaseActualQty(Long batchId) {
        PurchaseBatch batch = batchMapper.selectById(batchId);
        if (batch == null) {
            throw new BizException(ErrorCode.NOT_FOUND, "收书批次不存在: " + batchId);
        }
        if (!"receiving".equals(batch.getStatus())) {
            throw new BizException(ErrorCode.PARAM_ERROR, "批次已结批，不能继续入库");
        }
        // 条件更新避免并发丢加
        batchMapper.update(null, Wrappers.<PurchaseBatch>lambdaUpdate()
                .setSql("actual_qty = actual_qty + 1")
                .eq(PurchaseBatch::getId, batchId)
                .eq(PurchaseBatch::getStatus, "receiving"));
    }

    /** PB + yyyyMMdd + 3位流水（Redis INCR 日键，48h 过期） */
    private String nextBatchNo() {
        String date = LocalDate.now().format(DateTimeFormatter.BASIC_ISO_DATE);
        String key = "tserp:seq:batch:" + date;
        Long seq = redis.opsForValue().increment(key);
        redis.expire(key, Duration.ofHours(48));
        return "PB" + date + String.format("%03d", seq);
    }

    private PurchaseBatchVO toVO(PurchaseBatch b, Map<Long, String> supplierNames) {
        return PurchaseBatchVO.builder()
                .id(b.getId()).batchNo(b.getBatchNo())
                .supplierId(b.getSupplierId())
                .supplierName(b.getSupplierId() == null ? null : supplierNames.get(b.getSupplierId()))
                .totalWeight(b.getTotalWeight()).expectQty(b.getExpectQty()).actualQty(b.getActualQty())
                .totalCost(b.getTotalCost()).unitCost(b.getUnitCost())
                .status(b.getStatus()).receivedAt(b.getReceivedAt()).createdAt(b.getCreatedAt())
                .build();
    }
}
