package com.chengyi.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenApiConfig —— 接口文档基础信息
 * 作用：给 Knife4j 提供标题、描述与版本，访问 /api/doc.html 即可查看。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI chengyiOpenApi() {
        return new OpenAPI().info(new Info()
                .title("承艺 · 非遗数字传承平台接口")
                .description("毕业设计 P0 接口文档")
                .version("v0.1"));
    }
}
