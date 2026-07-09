package com.tserp.acquisition.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * 收书现场评估台账（A4）。
 *
 * @author tserp
 */
@Data
@TableName("acquisition_scan")
public class AcquisitionScan {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String requestId;
    private String isbn13;
    private Long buyerId;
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
