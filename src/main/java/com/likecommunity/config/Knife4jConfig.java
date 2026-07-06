package com.likecommunity.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Knife4j API 文档配置
 */
@Configuration
public class Knife4jConfig {

    @Bean
    public OpenAPI customOpenApi() {
        return new OpenAPI()
                .info(new Info()
                        .title("社区团购生活服务平台 API")
                        .version("1.0.0")
                        .description("技术栈: Spring Boot 3 + MyBatis-Plus + Redis + MySQL")
                        .contact(new Contact()
                                .name("Like Community")
                                .email("dev@likecommunity.com")));
    }
}
