package com.tserp.api.dto.purchase;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收书批次视图
 *
 * @author tserp
 */
@Data
@Builder
@Schema(description = "收书批次")
public class PurchaseBatchVO {

    private Long id;
    private String batchNo;
    private Long supplierId;
    private String supplierName;
    private BigDecimal totalWeight;
    private Integer expectQty;
    private Integer actualQty;
    private BigDecimal totalCost;
    private BigDecimal unitCost;
    @Schema(description = "receiving/closed")
    private String status;
    private LocalDateTime receivedAt;
    private LocalDateTime createdAt;

    @Schema(description = "已入库册数(book_item 计数)")
    private Integer itemCount;
    @Schema(description = "孔网参考估值 = Σ ref_price(中位×品相系数)")
    private BigDecimal estValue;
}
