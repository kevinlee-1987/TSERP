package com.tserp.infra.storage;

/**
 * 对象存储抽象（02 文档：阿里云 OSS / 腾讯 COS）。
 * V1 本地磁盘实现；云 OSS 凭证提供后新增实现并按配置切换。
 *
 * @author tserp
 */
public interface FileStorage {

    /**
     * 存储文件
     *
     * @param key 存储键（含路径），如 images/orig/xxx.jpg
     * @return 可访问 URL
     */
    String store(String key, byte[] content, String contentType);

    /** 读取文件内容 */
    byte[] load(String key);

    /** 存储键 → 可访问 URL */
    String urlOf(String key);
}
