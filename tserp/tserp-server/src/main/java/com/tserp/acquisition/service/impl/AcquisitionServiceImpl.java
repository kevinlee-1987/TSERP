package com.tserp.acquisition.service.impl;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.tserp.acquisition.entity.AcquisitionScan;
import com.tserp.acquisition.mapper.AcquisitionScanMapper;
import com.tserp.acquisition.service.AcquisitionService;
import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.acquisition.AcquisitionIndexRow;
import com.tserp.api.dto.acquisition.AcquisitionLedgerVO;
import com.tserp.api.dto.acquisition.AcquisitionLogReq;
import com.tserp.api.dto.acquisition.AcquisitionLogResult;
import com.tserp.api.dto.acquisition.AcquisitionScanItem;
import com.tserp.api.dto.pricing.PricingRuleDTO;
import com.tserp.pricing.service.PricingRuleService;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.List;

/**
 * @author tserp
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class AcquisitionServiceImpl implements AcquisitionService {

    private static final int MAX_INDEX_BATCH = 2000;

    private final AcquisitionScanMapper mapper;
    private final PricingRuleService pricingRuleService;

    @Override
    public List<AcquisitionIndexRow> indexDelta(long sinceEpochMillis, int limit) {
        LocalDateTime since = Instant.ofEpochMilli(Math.max(0L, sinceEpochMillis))
                .atZone(ZoneId.systemDefault()).toLocalDateTime();
        int batch = Math.min(Math.max(limit, 1), MAX_INDEX_BATCH);
        return mapper.indexDelta(since, batch);
    }

    @Override
    public List<PricingRuleDTO> rules() {
        return pricingRuleService.list();
    }

    @Override
    public AcquisitionLogResult log(AcquisitionLogReq req, long buyerId) {
        int created = 0;
        for (AcquisitionScanItem item : req.getItems()) {
            AcquisitionScan a = new AcquisitionScan();
            a.setRequestId(item.getRequestId());
            a.setIsbn13(item.getIsbn13());
            a.setBuyerId(buyerId);
            a.setGrade(item.getGrade());
            a.setSuggestion(item.getSuggestion());
            a.setSuggestBuyPrice(item.getSuggestBuyPrice());
            a.setActualBuyPrice(item.getActualBuyPrice());
            a.setDecision(item.getDecision());
            a.setRefPrice(item.getRefPrice());
            a.setMedianPrice(item.getMedianPrice());
            a.setDevice(item.getDevice());
            a.setScannedAt(item.getScannedAt());
            created += mapper.insertIgnore(a);
        }
        int skipped = req.getItems().size() - created;
        log.info("收书台账入账: 收书员={}, 上传 {}, 新入 {}, 重复跳过 {}",
                buyerId, req.getItems().size(), created, skipped);
        return new AcquisitionLogResult(created, skipped);
    }

    @Override
    public PageVO<AcquisitionLedgerVO> ledger(long current, long size, String isbn, Long buyerId, String decision) {
        IPage<AcquisitionLedgerVO> page = mapper.pageLedger(
                new Page<>(current, size), isbn, buyerId, decision);
        return new PageVO<>(page.getRecords(), page.getTotal(), page.getCurrent(), page.getSize());
    }
}
