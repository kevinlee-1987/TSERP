package com.tserp.channel.adapter.ali;

import cn.hutool.crypto.digest.HMac;
import cn.hutool.crypto.digest.HmacAlgorithm;
import cn.hutool.http.HttpRequest;
import cn.hutool.http.HttpResponse;
import cn.hutool.json.JSONObject;
import cn.hutool.json.JSONUtil;
import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;

import java.nio.charset.StandardCharsets;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * 阿里开放平台共享客户端（1688 / Alibaba.com 通用）：参数签名（_aop_signature，HMAC-SHA1）
 * + OAuth 授权 URL + 换/刷 token + 网关调用 + 图片银行。
 *
 * <p>移植自 ec-kevinai 的 ali-client.ts（生产可用）。1688 与 Alibaba.com 同属阿里开放平台，
 * 签名/授权流程一致，仅 endpoint/appKey 不同。
 *
 * <p>⚠️ 建品/交易 API 的字段以 1688 开放平台文档为准，key 联调时最终校准（标 TODO(BIZ)）。
 * 可离线验证的部分：签名确定性、授权 URL 构造。
 *
 * @author tserp
 */
public class AliClient {

    private final String appKey;
    private final String appSecret;
    private final String redirectUri;
    private final String authBaseUrl;   // 如 https://auth.1688.com/oauth/authorize
    private final String gatewayUrl;    // 如 https://gw.open.1688.com/openapi
    private final String site;          // '1688' | 'alibaba'
    private final int timeoutMs;

    public AliClient(String appKey, String appSecret, String redirectUri,
                     String authBaseUrl, String gatewayUrl, String site, int timeoutMs) {
        this.appKey = appKey;
        this.appSecret = appSecret;
        this.redirectUri = redirectUri;
        this.authBaseUrl = authBaseUrl;
        this.gatewayUrl = gatewayUrl;
        this.site = site;
        this.timeoutMs = timeoutMs > 0 ? timeoutMs : 20000;
    }

    /**
     * 1688/CBU 签名：HMAC-SHA1(appSecret, apiPath + 按 key 排序后的 key+value 拼接)，hex 大写。
     * apiPath 形如 {@code param2/1/com.alibaba.product/alibaba.product.add/{appKey}}。
     * 结果作为 {@code _aop_signature} 传参。（纯函数，便于离线验证签名确定性。）
     */
    public static String signParams(String apiPath, Map<String, String> params, String secret) {
        List<String> keys = new ArrayList<>();
        for (Map.Entry<String, String> e : params.entrySet()) {
            if ("_aop_signature".equals(e.getKey())) {
                continue;
            }
            if (e.getValue() == null || e.getValue().isEmpty()) {
                continue;
            }
            keys.add(e.getKey());
        }
        Collections.sort(keys);
        StringBuilder base = new StringBuilder(apiPath);
        for (String k : keys) {
            base.append(k).append(params.get(k));
        }
        HMac mac = new HMac(HmacAlgorithm.HmacSHA1, secret.getBytes(StandardCharsets.UTF_8));
        return mac.digestHex(base.toString()).toUpperCase();
    }

    /** OAuth 授权跳转 URL。 */
    public String buildAuthorizeUrl(String state) {
        return authBaseUrl
                + "?client_id=" + enc(appKey)
                + "&site=" + enc(site)
                + "&redirect_uri=" + enc(redirectUri)
                + "&state=" + enc(state);
    }

    /** 用 code 换 access token。 */
    public TokenResult exchangeCode(String code) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("grant_type", "authorization_code");
        body.put("code", code);
        body.put("client_id", appKey);
        body.put("client_secret", appSecret);
        body.put("redirect_uri", redirectUri);
        return oauth(body);
    }

    /** 用 refresh_token 刷新 access token。 */
    public TokenResult refreshToken(String refreshToken) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("grant_type", "refresh_token");
        body.put("refresh_token", refreshToken);
        body.put("client_id", appKey);
        body.put("client_secret", appSecret);
        return oauth(body);
    }

    private TokenResult oauth(Map<String, Object> body) {
        String url = gatewayUrl + "/http/1/system.oauth2/getToken/" + appKey;
        String resp;
        try (HttpResponse http = HttpRequest.post(url).form(body).timeout(timeoutMs).execute()) {
            if (!http.isOk()) {
                throw new BizException(ErrorCode.CHANNEL_API_ERROR, "阿里换/刷 token 失败 " + http.getStatus());
            }
            resp = http.body();
        }
        JSONObject data = JSONUtil.parseObj(resp);
        String token = data.getStr("access_token");
        if (token == null || token.isBlank()) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "阿里换/刷 token 返回异常：" + data.getStr("error", "no token"));
        }
        LocalDateTime expireAt = null;
        Long expiresIn = data.getLong("expires_in");
        if (expiresIn != null && expiresIn > 0) {
            expireAt = LocalDateTime.now().plusSeconds(expiresIn);
        }
        return new TokenResult(token, data.getStr("refresh_token"), expireAt, data.getStr("resource_owner"));
    }

    /**
     * 调用某个 API。namespace+apiName 形如 ('com.alibaba.product','alibaba.product.add')。
     * 自动拼 apiPath（含 appKey）、加公共参数与签名（_aop_signature），POST form-urlencoded 到网关。
     *
     * @param binaryKeys TOP/1688 规则：随 body 发送但**不参与签名**的二进制参数（可空）
     */
    public JSONObject call(String namespace, String apiName, String accessToken,
                           Map<String, String> params, Set<String> binaryKeys) {
        String apiPath = "param2/1/" + namespace + "/" + apiName + "/" + appKey;
        Map<String, String> all = new LinkedHashMap<>(params);
        all.put("access_token", accessToken);
        all.put("_aop_timestamp", String.valueOf(System.currentTimeMillis()));

        Map<String, String> toSign = new LinkedHashMap<>(all);
        if (binaryKeys != null) {
            for (String k : binaryKeys) {
                toSign.remove(k);
            }
        }
        all.put("_aop_signature", signParams(apiPath, toSign, appSecret));

        // form(Map<String,Object>) 需要 Object 值
        Map<String, Object> form = new LinkedHashMap<>(all);
        String resp;
        try (HttpResponse http = HttpRequest.post(gatewayUrl + "/" + apiPath)
                .form(form).timeout(timeoutMs).execute()) {
            if (!http.isOk()) {
                String snippet = http.body();
                if (snippet != null && snippet.length() > 300) {
                    snippet = snippet.substring(0, 300);
                }
                throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                        "阿里 API " + apiName + " 失败 " + http.getStatus() + (snippet != null ? " " + snippet : ""));
            }
            resp = http.body();
        } catch (BizException e) {
            throw e;
        } catch (Exception e) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "阿里 API " + apiName + " 请求失败/超时：" + e.getMessage());
        }
        return JSONUtil.parseObj(resp);
    }

    public JSONObject call(String namespace, String apiName, String accessToken, Map<String, String> params) {
        return call(namespace, apiName, accessToken, params, null);
    }

    // ── 图片银行（建品硬依赖：外部图 URL 1688 不收，须先传换 img/ibank 地址）──

    /** 创建图片银行相册，返回 albumID。authority='1' 实测可用。 */
    public long createAlbum(String accessToken, String name) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("name", name);
        p.put("authority", "1");
        p.put("webSite", site);
        JSONObject r = call("com.alibaba.product", "alibaba.photobank.album.add", accessToken, p);
        Long albumId = r.getLong("albumID");
        if (albumId == null) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "1688 创建相册失败：" + r.getStr("errMsg", r.getStr("errCode", "无 albumID")));
        }
        return albumId;
    }

    /**
     * 上传一张图到图片银行相册，返回 1688 内部 {@code img/ibank/...} 地址（建品 primaryPicture 须用它）。
     * imageBytes 走 base64 且**参与签名**（实测剔除会 400）。errorCode 13=相册已满。
     */
    public String uploadPhoto(String accessToken, String name, String imageBase64, long albumId) {
        Map<String, String> p = new LinkedHashMap<>();
        p.put("name", name);
        p.put("webSite", site);
        p.put("imageBytes", imageBase64);
        p.put("albumID", String.valueOf(albumId));
        JSONObject r = call("com.alibaba.product", "alibaba.photobank.photo.add", accessToken, p);
        String errorCode = r.getStr("errorCode");
        if ("13".equals(errorCode)) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR, "1688 图片银行相册已满(13)");
        }
        JSONObject image = r.getJSONObject("image");
        String url = image != null ? image.getStr("url") : null;
        if (!"0".equals(errorCode) || url == null) {
            throw new BizException(ErrorCode.CHANNEL_API_ERROR,
                    "1688 图片上传失败：" + r.getStr("errorMessage", r.getStr("errorCode", "无 url")));
        }
        return url;
    }

    private static String enc(String s) {
        return java.net.URLEncoder.encode(s, StandardCharsets.UTF_8);
    }

    /** OAuth 换/刷 token 结果。 */
    public record TokenResult(String accessToken, String refreshToken, LocalDateTime expireAt, String externalId) {
    }
}
