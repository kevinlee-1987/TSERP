package com.tserp.system.service;

import com.tserp.system.vo.DashboardStatsVO;

/**
 * 工作台统计（跨模块只读聚合，经各模块 Service 计数）。
 *
 * @author tserp
 */
public interface DashboardService {

    DashboardStatsVO stats();
}
