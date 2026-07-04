package com.tserp.api.enums;

import lombok.AllArgsConstructor;
import lombok.Getter;

/**
 * 商品链接模式：AGGR=ISBN+品相聚合链接多库存（默认）；SINGLE=高价书单册单链接
 *
 * @author tserp
 */
@Getter
@AllArgsConstructor
public enum ListingMode {

    AGGR("聚合"),
    SINGLE("单册");

    private final String label;
}
