package com.hkd.exchange.account.config;

import io.swagger.v3.oas.models.ExternalDocumentation;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Contact;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.info.License;
import io.swagger.v3.oas.models.servers.Server;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.List;

/**
 * OpenAPI/Swagger配置
 *
 * 访问地址：
 * - Swagger UI: http://localhost:8002/swagger-ui.html
 * - API Docs: http://localhost:8002/v3/api-docs
 *
 * @author HKD Exchange
 */
@Configuration
public class OpenApiConfig {

    @Bean
    public OpenAPI accountServiceOpenAPI() {
        return new OpenAPI()
                .info(new Info()
                        .title("HKD Account Service API")
                        .description("HKD交易所账户服务 - 复式记账系统API文档\n\n" +
                                "⚠️⚠️⚠️ 安全级别：最高 ⚠️⚠️⚠️\n\n" +
                                "## 核心功能\n" +
                                "- 复式记账账户管理\n" +
                                "- 多币种余额查询\n" +
                                "- 资金冻结/解冻\n" +
                                "- 交易记录查询\n" +
                                "- 借贷平衡验证\n\n" +
                                "## 技术特性\n" +
                                "- 分布式锁（Redisson）\n" +
                                "- 乐观锁（version）\n" +
                                "- 二级缓存（Caffeine + Redis）\n" +
                                "- 幂等性保证（business_id）")
                        .version("1.0.0")
                        .contact(new Contact()
                                .name("HKD Exchange Team")
                                .email("dev@hkd-exchange.com")
                                .url("https://hkd-exchange.com"))
                        .license(new License()
                                .name("Apache 2.0")
                                .url("https://www.apache.org/licenses/LICENSE-2.0.html")))
                .servers(List.of(
                        new Server()
                                .url("http://localhost:8002")
                                .description("开发环境"),
                        new Server()
                                .url("https://api-staging.hkd-exchange.com")
                                .description("测试环境"),
                        new Server()
                                .url("https://api.hkd-exchange.com")
                                .description("生产环境")))
                .externalDocs(new ExternalDocumentation()
                        .description("HKD Account Service 详细文档")
                        .url("https://docs.hkd-exchange.com/account-service"));
    }
}
