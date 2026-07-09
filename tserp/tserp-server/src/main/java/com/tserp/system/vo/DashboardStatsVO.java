package com.tserp.system.vo;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

/**
 * 工作台数字卡片统计（03 文档 A3）
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "工作台统计")
public class DashboardStatsVO {

    @Schema(description = "今日入库册数")
    private long todayInbound;

    @Schema(description = "待上架册数（book_item INBOUND）")
    private long pendingListing;

    @Schema(description = "待发货订单数（orders WAIT_SHIP）")
    private long pendingShip;

    @Schema(description = "异常单数（orders REFUNDING）")
    private long abnormalOrder;
}
