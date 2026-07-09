package com.tserp.acquisition;

import com.tserp.acquisition.entity.AcquisitionScan;
import com.tserp.acquisition.mapper.AcquisitionScanMapper;
import com.tserp.acquisition.service.impl.AcquisitionServiceImpl;
import com.tserp.api.dto.acquisition.AcquisitionLogReq;
import com.tserp.api.dto.acquisition.AcquisitionLogResult;
import com.tserp.api.dto.acquisition.AcquisitionScanItem;
import com.tserp.pricing.service.PricingRuleService;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.mockito.junit.jupiter.MockitoSettings;
import org.mockito.quality.Strictness;

import java.time.LocalDateTime;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

/**
 * 收书评估服务单测：入账去重计数 + 索引 limit 钳制/buyerId 覆盖。
 *
 * @author tserp
 */
@ExtendWith(MockitoExtension.class)
@MockitoSettings(strictness = Strictness.LENIENT)
class AcquisitionServiceTest {

    @Mock
    private AcquisitionScanMapper mapper;
    @Mock
    private PricingRuleService pricingRuleService;
    @InjectMocks
    private AcquisitionServiceImpl service;

    private AcquisitionScanItem item(String reqId) {
        AcquisitionScanItem i = new AcquisitionScanItem();
        i.setRequestId(reqId);
        i.setIsbn13("9787536692930");
        i.setDecision("TAKEN");
        return i;
    }

    @Test
    @DisplayName("入账：request_id 重放 INSERT IGNORE 计入 skipped，buyerId 落库")
    void log_countsCreatedAndSkipped() {
        // 第一条新入(1)，第二条重复(0)
        when(mapper.insertIgnore(any(AcquisitionScan.class))).thenReturn(1, 0);
        AcquisitionLogReq req = new AcquisitionLogReq();
        req.setItems(List.of(item("r1"), item("r2")));

        AcquisitionLogResult r = service.log(req, 7L);

        assertEquals(1, r.getCreated());
        assertEquals(1, r.getSkipped());
        ArgumentCaptor<AcquisitionScan> cap = ArgumentCaptor.forClass(AcquisitionScan.class);
        verify(mapper, org.mockito.Mockito.times(2)).insertIgnore(cap.capture());
        assertEquals(7L, cap.getAllValues().get(0).getBuyerId());
    }

    @Test
    @DisplayName("索引：limit 超上限钳到 2000，since=0 转纪元起点")
    void indexDelta_clampsLimit() {
        service.indexDelta(0L, 999_999);
        verify(mapper).indexDelta(any(LocalDateTime.class), eq(2000));
    }
}
