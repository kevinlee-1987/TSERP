package com.tserp.channel.adapter.ali;

import lombok.Data;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.stereotype.Component;

/**
 * 1688 开放平台接入配置（tserp.channel.ali1688.*）。
 * appKey/appSecret/token 走 channel_shop（AES 加密），此处只放端点与建品默认值。
 *
 * @author tserp
 */
@Data
@Component
@ConfigurationProperties(prefix = "tserp.channel.ali1688")
public class Ali1688Properties {

    /** OAuth 授权页。 */
    private String authBaseUrl = "https://auth.1688.com/oauth/authorize";
    /** 开放平台网关。 */
    private String gatewayUrl = "https://gw.open.1688.com/openapi";
    /** 回调地址（须与开放平台后台登记一致；免登录，走 SaToken 放行的 /api/open/callback/**）。 */
    private String redirectUri = "http://localhost:8080/api/open/callback/ali1688/oauth";
    /** site 标识。 */
    private String site = "1688";
    /** 调用超时（ms）。 */
    private int timeoutMs = 20000;

    /** 图片银行相册 ID；为空则首次建品时自动新建。 */
    private Long albumId;
    /** 默认建品叶子类目 ID（二手书典型类目）；TODO(BIZ) 联调按实际叶子类目校准。 */
    private Long defaultCategoryId;
    /** 默认起订量 MOQ（二手书一书一码，通常 1）。 */
    private int defaultMoq = 1;
    /** 计量单位。 */
    private String unit = "件";
    /** 发货地址 ID（可空）。 */
    private Long sendAddressId;
    /** 运费模板 ID（可空，缺省卖家承担运费）。 */
    private Long freightTemplateId;

    /** 件重尺默认值（官方物流类目必填）：二手书默认 500g / 21×15×2 cm。 */
    private int defaultWeightG = 500;
    private int defaultLengthCm = 21;
    private int defaultWidthCm = 15;
    private int defaultHeightCm = 2;
}
