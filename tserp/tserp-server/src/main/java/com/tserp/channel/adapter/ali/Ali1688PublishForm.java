package com.tserp.channel.adapter.ali;

import lombok.Data;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

/**
 * 1688 发布编辑器的可编辑字段全集（ERP 字段一一映射的落点）。
 * 由 {@code resolvePublishForm} 按书目预填，编辑器可逐字段改，{@code publishForm} 据此建品。
 * 二手书固定字段（起订量=1/单位=件/报价=按数量/货源=现货/库存下单减）不在此，由 adapter 写死。
 *
 * @author tserp
 */
@Data
public class Ali1688PublishForm {

    /** 叶子类目 ID */
    private Long categoryId;
    /** 商品标题（≤60 半角） */
    private String title;
    /** 售价（元） */
    private BigDecimal price;
    /** 可售总量 */
    private Integer qty;
    /** 主图 URL（我方，发布时传图片银行换 ibank 地址） */
    private List<String> images;
    /** 品相码（详情/属性用） */
    private String conditionGrade;

    // 件重尺（可逐本改）
    private Integer weightG;
    private Integer lengthCm;
    private Integer widthCm;
    private Integer heightCm;

    /** 发货地址 ID（店铺发货地址，getSchema 拉取） */
    private Long sendAddressId;
    /** 运费模板 ID（可空=卖家承担） */
    private Long freightTemplateId;
    /** 发货时间选项 value（可空） */
    private Object deliveryTime;

    /**
     * 类目属性（p-XXX → 值）。枚举值为 {@code {value,text}}，文本为 String。
     * 由 BookCatPropMapper 按书目预填，编辑器可改。
     */
    private Map<String, Object> catProp;
}
