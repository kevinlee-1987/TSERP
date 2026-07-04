package com.tserp.wms.event;

/**
 * 图书实例进入在库状态事件（上架绑位/退货重上架触发）。
 * product 模块监听并执行聚合链接自动补货（03 文档 6.7）；
 * 用 Spring 事件解耦 wms→product，避免模块循环依赖。
 *
 * @author tserp
 */
public record ItemInStockEvent(String isbn13, String conditionGrade) {
}
