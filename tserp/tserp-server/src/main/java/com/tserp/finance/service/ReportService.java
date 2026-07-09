package com.tserp.finance.service;

import com.tserp.api.dto.report.ReportVOs;

import java.util.List;

/**
 * 进销存与财务报表（03 文档 5.2）
 *
 * @author tserp
 */
public interface ReportService {

    /** 进销存日报：近 N 天入库/出库/销售额 */
    List<ReportVOs.DailyRow> daily(int days);

    /**
     * 利润报表
     *
     * @param dim channel/batch（category 需书目分类字段，暂不支持）
     */
    List<ReportVOs.ProfitRow> profit(String dim);

    /** 库龄分布（在库） */
    List<ReportVOs.AgingRow> aging();

    /** 分拣人效：近 N 天各分拣员日入库量 */
    List<ReportVOs.SorterKpiRow> sorterKpi(int days);

    /** 进货估值-供应商维度：孔网估值(Σ ref_price) vs 成本，毛估 */
    List<ReportVOs.PurchaseValueRow> purchaseValue();
}
