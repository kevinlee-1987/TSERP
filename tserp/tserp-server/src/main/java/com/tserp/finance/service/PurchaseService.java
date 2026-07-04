package com.tserp.finance.service;

import com.tserp.api.dto.PageVO;
import com.tserp.api.dto.purchase.PurchaseBatchCreateRequest;
import com.tserp.api.dto.purchase.PurchaseBatchVO;
import com.tserp.api.dto.purchase.SupplierDTO;

import java.util.List;

/**
 * 采购（收书）管理
 *
 * @author tserp
 */
public interface PurchaseService {

    List<SupplierDTO> supplierList();

    Long supplierSave(SupplierDTO dto);

    void supplierDelete(Long id);

    /** 创建收书批次（batch_no 自动生成 PB+yyyyMMdd+3位流水） */
    PurchaseBatchVO batchCreate(PurchaseBatchCreateRequest req);

    PageVO<PurchaseBatchVO> batchPage(long current, long size, String status);

    /**
     * 结批（03 文档 6.5）：unit_cost = total_cost / 实际册数（4位），
     * 分摊 cost_allocated 保留2位、除不尽差额记末件（按 item id 升序的最后一册），
     * 保证 Σcost_allocated == total_cost。此后退货重上架不改成本。
     *
     * @return 分摊册数
     */
    int batchClose(Long batchId);

    /** 入库成功后批次实收册数 +1（仅 receiving 状态可加） */
    void increaseActualQty(Long batchId);
}
