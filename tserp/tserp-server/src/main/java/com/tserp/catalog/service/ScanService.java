package com.tserp.catalog.service;

import com.tserp.api.dto.scan.ScanRequest;
import com.tserp.api.dto.scan.ScanVO;

/**
 * PDA 扫码编排：书目匹配（T1.1）+ 价格链（T1.2）+ 定价建议（T1.3）逐步接入
 *
 * @author tserp
 */
public interface ScanService {

    ScanVO scan(ScanRequest req);
}
