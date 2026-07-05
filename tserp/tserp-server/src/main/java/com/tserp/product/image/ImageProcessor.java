package com.tserp.product.image;

/**
 * 图片处理抽象（03 文档 6.6）。
 * V1 本地基础处理（等比缩放+白底方图=渠道规格）；
 * 云 API（阿里云智能媒体：矫正/抠图/增强/角标）接入后按配置替换。
 *
 * @author tserp
 */
public interface ImageProcessor {

    /**
     * 处理为渠道规格方图
     *
     * @param source 原图字节
     * @param size   目标边长（主图 800）
     * @return JPEG 字节
     */
    byte[] process(byte[] source, int size);
}
