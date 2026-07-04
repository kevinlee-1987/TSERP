package com.tserp.channel.adapter;

import lombok.Builder;
import lombok.Data;

import java.math.BigDecimal;
import java.util.List;

/**
 * 上架指令（渠道无关的商品要素）
 *
 * @author tserp
 */
@Data
@Builder
public class PublishCommand {

    private String isbn13;
    private String title;
    private String conditionGrade;
    private BigDecimal price;
    private int qty;
    private List<String> images;
}
