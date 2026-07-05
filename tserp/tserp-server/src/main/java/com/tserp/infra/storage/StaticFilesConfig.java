package com.tserp.infra.storage;

import lombok.RequiredArgsConstructor;
import org.springframework.context.annotation.Configuration;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

/**
 * 本地存储静态映射：/files/** → 存储目录（云 OSS 接入后由 CDN 直出，此映射弃用）
 *
 * @author tserp
 */
@Configuration
@RequiredArgsConstructor
public class StaticFilesConfig implements WebMvcConfigurer {

    private final LocalFileStorage localFileStorage;

    @Override
    public void addResourceHandlers(ResourceHandlerRegistry registry) {
        registry.addResourceHandler("/files/**")
                .addResourceLocations("file:" + localFileStorage.getBaseDir() + "/");
    }
}
