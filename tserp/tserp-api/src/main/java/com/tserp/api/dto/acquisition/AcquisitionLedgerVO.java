package com.tserp.api.dto.acquisition;

import io.swagger.v3.oas.annotations.media.Schema;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收书台账查询行（A4，Admin）。
 *
 * @author tserp
 */
@Data
@Schema(description = "收书台账")
public class AcquisitionLedgerVO {

    private Long id;
    private String isbn13;
    private String title;
    private Long buyerId;
    private String buyerName;
    private String grade;
    private String suggestion;
    private BigDecimal suggestBuyPrice;
    private BigDecimal actualBuyPrice;
    private String decision;
    private BigDecimal refPrice;
    private BigDecimal medianPrice;
    private String device;
    private LocalDateTime scannedAt;
    private LocalDateTime createdAt;
}
