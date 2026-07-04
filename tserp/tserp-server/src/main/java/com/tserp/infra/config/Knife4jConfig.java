package com.tserp.infra.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档信息，访问 /doc.html
 *
 * @author tserp
 */
@Configuration
public class Knife4jConfig {

    @Bean
    public OpenAPI tserpOpenApi() {
        return new OpenAPI().info(new Info()
                .title("TSERP 二手图书 ERP")
                .description("PDA 端 /api/pda/**，管理端 /api/admin/**，回调 /api/open/**；除登录外均需请求头 tserp-token")
                .version("0.1.0"));
    }
}
