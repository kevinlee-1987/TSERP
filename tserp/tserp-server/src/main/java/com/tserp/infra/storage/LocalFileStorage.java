package com.tserp.infra.storage;

import com.tserp.common.exception.BizException;
import com.tserp.common.exception.ErrorCode;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * 本地磁盘存储：文件落 tserp.storage.local-dir，经 /files/** 静态映射访问
 *
 * @author tserp
 */
@Slf4j
@Component
public class LocalFileStorage implements FileStorage {

    private final Path baseDir;

    public LocalFileStorage(@Value("${tserp.storage.local-dir:./data/files}") String localDir) {
        this.baseDir = Path.of(localDir).toAbsolutePath().normalize();
        try {
            Files.createDirectories(baseDir);
        } catch (IOException e) {
            throw new IllegalStateException("本地存储目录创建失败: " + baseDir, e);
        }
    }

    @Override
    public String store(String key, byte[] content, String contentType) {
        Path target = resolve(key);
        try {
            Files.createDirectories(target.getParent());
            Files.write(target, content);
        } catch (IOException e) {
            throw new BizException(ErrorCode.SYSTEM_ERROR, "文件写入失败: " + e.getMessage());
        }
        return urlOf(key);
    }

    @Override
    public byte[] load(String key) {
        try {
            return Files.readAllBytes(resolve(key));
        } catch (IOException e) {
            throw new BizException(ErrorCode.NOT_FOUND, "文件不存在: " + key);
        }
    }

    @Override
    public String urlOf(String key) {
        return "/files/" + key;
    }

    /** 防路径穿越 */
    private Path resolve(String key) {
        Path target = baseDir.resolve(key).normalize();
        if (!target.startsWith(baseDir)) {
            throw new BizException(ErrorCode.PARAM_ERROR, "非法存储键: " + key);
        }
        return target;
    }

    public Path getBaseDir() {
        return baseDir;
    }
}
