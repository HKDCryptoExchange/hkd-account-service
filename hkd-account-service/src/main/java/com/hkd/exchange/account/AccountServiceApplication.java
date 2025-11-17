package com.hkd.exchange.account;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.transaction.annotation.EnableTransactionManagement;

/**
 * HKD账户服务启动类
 *
 * ⚠️⚠️⚠️ 安全级别：最高 ⚠️⚠️⚠️
 *
 * 核心功能：
 * 1. 复式记账账户管理
 * 2. 资金冻结/解冻
 * 3. 多币种余额查询
 * 4. 账户快照与对账
 *
 * @author HKD Exchange
 */
@SpringBootApplication(scanBasePackages = "com.hkd.exchange.account")
@MapperScan("com.hkd.exchange.account.dao.mapper")
@EnableCaching
@EnableTransactionManagement
@EnableFeignClients
public class AccountServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AccountServiceApplication.class, args);
    }
}
