package com.hkd.exchange.account;

import org.junit.jupiter.api.BeforeAll;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

/**
 * 集成测试基类
 * 使用Testcontainers启动PostgreSQL和Redis容器
 *
 * @author HKD Exchange
 */
@SpringBootTest
@ActiveProfiles("test")
@Testcontainers
public abstract class BaseIntegrationTest {

    /**
     * PostgreSQL容器
     */
    static final PostgreSQLContainer<?> POSTGRES = new PostgreSQLContainer<>(
            DockerImageName.parse("postgres:16-alpine"))
            .withDatabaseName("hkd_account_test")
            .withUsername("test")
            .withPassword("test")
            .withReuse(true);

    /**
     * Redis容器
     */
    static final GenericContainer<?> REDIS = new GenericContainer<>(
            DockerImageName.parse("redis:7.2-alpine"))
            .withExposedPorts(6379)
            .withReuse(true);

    @BeforeAll
    static void beforeAll() {
        POSTGRES.start();
        REDIS.start();
    }

    /**
     * 动态配置数据源和Redis连接
     */
    @DynamicPropertySource
    static void configureProperties(DynamicPropertyRegistry registry) {
        // PostgreSQL配置
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);

        // Redis配置
        registry.add("spring.data.redis.host", REDIS::getHost);
        registry.add("spring.data.redis.port", () -> REDIS.getMappedPort(6379));
        registry.add("spring.data.redis.password", () -> "");

        // Redisson配置
        registry.add("spring.redis.redisson.config",
                () -> String.format("""
                        singleServerConfig:
                          address: "redis://%s:%d"
                          connectionMinimumIdleSize: 1
                          connectionPoolSize: 5
                        """, REDIS.getHost(), REDIS.getMappedPort(6379)));
    }
}
