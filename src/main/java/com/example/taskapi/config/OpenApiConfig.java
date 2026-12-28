package com.example.taskapi.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * OpenAPI 文档元信息（第 5 周 v1.0 收尾）：
 * 默认 springdoc 生成的文档标题是 "OpenAPI definition"、版本是 "v0"，
 * 发布版应改成项目名与 1.0.0，导出的 docs/openapi.json 才是一份正式接口文档。
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI taskApiOpenApi() {
        return new OpenAPI().info(new Info()
                .title("任务管理 API")
                .version("1.0.0")
                .description("项目 / 任务 / 评论三模块 + 状态机流转 + 关联查询（第 5 周 v1.0 发布版）"));
    }
}
