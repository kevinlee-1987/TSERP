package com.tserp.finance.service.impl;

import com.tserp.api.dto.report.ReportVOs;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import com.tserp.finance.mapper.ReportMapper;
import com.tserp.finance.service.ReportService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * @author tserp
 */
@Service
@RequiredArgsConstructor
public class ReportServiceImpl implements ReportService {

    private final ReportMapper reportMapper;

    @Override
    public List<ReportVOs.DailyRow> daily(int days) {
        LocalDateTime since = LocalDate.now().minusDays(days - 1L).atStartOfDay();
        Map<String, Long> inbound = toCountMap(reportMapper.dailyInbound(since));
        Map<String, Long> outbound = toCountMap(reportMapper.dailyOutbound(since));
        Map<String, BigDecimal> sales = reportMapper.dailySales(since).stream()
                .collect(Collectors.toMap(m -> String.valueOf(m.get("d")),
                        m -> new BigDecimal(String.valueOf(m.get("amt")))));

        List<ReportVOs.DailyRow> rows = new ArrayList<>();
        for (int i = days - 1; i >= 0; i--) {
            String date = LocalDate.now().minusDays(i).toString();
            rows.add(ReportVOs.DailyRow.builder()
                    .date(date)
                    .inboundCount(inbound.getOrDefault(date, 0L))
                    .outboundCount(outbound.getOrDefault(date, 0L))
                    .salesAmount(sales.getOrDefault(date, BigDecimal.ZERO))
                    .build());
        }
        return rows;
    }

    @Override
    public List<ReportVOs.ProfitRow> profit(String dim) {
        List<Map<String, Object>> base;
        Map<String, Map<String, Object>> fees = Map.of();
        switch (dim == null ? "channel" : dim) {
            case "channel" -> {
                base = reportMapper.profitByChannel();
                fees = reportMapper.feesByChannel().stream()
                        .collect(Collectors.toMap(m -> String.valueOf(m.get("dimension")),
                                Function.identity()));
            }
            case "batch" -> base = reportMapper.profitByBatch();
            case "category" -> throw new BizException(ErrorCode.PARAM_ERROR,
                    "书目暂无分类字段，category 维度待类目体系建立后支持");
            default -> throw new BizException(ErrorCode.PARAM_ERROR, "非法维度: " + dim);
        }

        Map<String, Map<String, Object>> feeMap = fees;
        return base.stream().map(row -> {
            String dimension = String.valueOf(row.get("dimension"));
            BigDecimal revenue = decimal(row.get("revenue"));
            BigDecimal bookCost = decimal(row.get("bookCost"));
            Map<String, Object> fee = feeMap.get(dimension);
            BigDecimal platformFee = fee == null ? BigDecimal.ZERO : decimal(fee.get("platformFee"));
            BigDecimal shipCost = fee == null ? BigDecimal.ZERO : decimal(fee.get("shipCost"));
            return ReportVOs.ProfitRow.builder()
                    .dimension(dimension)
                    .orderCount(count(row.get("orderCount")))
                    .itemCount(count(row.get("itemCount")))
                    .revenue(revenue)
                    .bookCost(bookCost)
                    .platformFee(platformFee)
                    .shipCost(shipCost)
                    .profit(revenue.subtract(bookCost).subtract(platformFee).subtract(shipCost))
                    .build();
        }).toList();
    }

    @Override
    public List<ReportVOs.AgingRow> aging() {
        List<String> order = List.of("0-30天", "31-60天", "61-90天", "90天以上");
        Map<String, Map<String, Object>> byBucket = reportMapper.agingBuckets().stream()
                .collect(Collectors.toMap(m -> String.valueOf(m.get("bucket")), Function.identity()));
        return order.stream().map(bucket -> {
            Map<String, Object> row = byBucket.get(bucket);
            return ReportVOs.AgingRow.builder()
                    .bucket(bucket)
                    .itemCount(row == null ? 0L : count(row.get("cnt")))
                    .refValue(row == null ? BigDecimal.ZERO : decimal(row.get("refValue")))
                    .build();
        }).toList();
    }

    @Override
    public List<ReportVOs.SorterKpiRow> sorterKpi(int days) {
        LocalDateTime since = LocalDate.now().minusDays(days - 1L).atStartOfDay();
        return reportMapper.sorterKpi(since).stream()
                .map(m -> ReportVOs.SorterKpiRow.builder()
                        .sorterId(count(m.get("sorterId")))
                        .sorterName(String.valueOf(m.get("sorterName")))
                        .date(String.valueOf(m.get("d")))
                        .inboundCount(count(m.get("cnt")))
                        .build())
                .toList();
    }

    @Override
    public List<ReportVOs.PurchaseValueRow> purchaseValue() {
        return reportMapper.purchaseValueBySupplier().stream().map(row -> {
            BigDecimal est = decimal(row.get("estValue"));
            BigDecimal cost = decimal(row.get("totalCost"));
            return ReportVOs.PurchaseValueRow.builder()
                    .supplierId(count(row.get("supplierId")))
                    .supplierName(row.get("supplierName") == null ? null : String.valueOf(row.get("supplierName")))
                    .batchCount(count(row.get("batchCount")))
                    .itemCount(count(row.get("itemCount")))
                    .estValue(est)
                    .totalCost(cost)
                    .gross(est.subtract(cost))
                    .build();
        }).toList();
    }

    private Map<String, Long> toCountMap(List<Map<String, Object>> rows) {
        return rows.stream().collect(Collectors.toMap(
                m -> String.valueOf(m.get("d")), m -> count(m.get("cnt"))));
    }

    private BigDecimal decimal(Object value) {
        return value == null ? BigDecimal.ZERO : new BigDecimal(String.valueOf(value));
    }

    private Long count(Object value) {
        return value == null ? 0L : Long.parseLong(String.valueOf(value));
    }
}
