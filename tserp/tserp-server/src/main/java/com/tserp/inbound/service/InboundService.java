package com.tserp.inbound.service;

import com.tserp.api.dto.inbound.BindLocationRequest;
import com.tserp.api.dto.inbound.InboundRequest;
import com.tserp.api.dto.inbound.InboundVO;

import java.util.List;

/**
 * 分拣入库（03 文档 5.1）
 *
 * @author tserp
 */
public interface InboundService {

    /**
     * 入库：幂等校验 → 生成 item_code → book_item(INBOUND) → 计算 ref_price
     * → stock_log(INBOUND) → 批次 actual_qty+1；返回打印指令
     */
    InboundVO inbound(InboundRequest req, Long operatorId);

    /** 上架绑位：INBOUND → IN_STOCK，stock_log(MOVE) */
    void bindLocation(BindLocationRequest req, Long operatorId);

    /** 号段预取（离线盲收），单次上限 500 */
    List<String> codeSegment(int count);
}
