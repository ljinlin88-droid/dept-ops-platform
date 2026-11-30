package com.aidept.ops.config;

import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI opsPlatformOpenApi() {
        return new OpenAPI()
                .servers(List.of(new Server().url("/").description("当前服务地址")))
                .info(new Info()
                        .title("部门运维系统管理平台 API")
                        .version("1.0.0")
                        .description("人工智能事业部内部运维系统台账与交接资料管理接口文档（T-13）")
                        .contact(new Contact().name("人工智能事业部运维平台")));
    }
}
