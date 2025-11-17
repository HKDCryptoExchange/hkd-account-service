package com.hkd.exchange.account.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.cache.CacheManager;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.util.concurrent.TimeUnit;

/**
 * 缓存配置 - Caffeine本地缓存
 *
 * 缓存策略：
 * 1. balance-cache：余额缓存，TTL 10秒
 * 2. account-cache：账户信息缓存，TTL 5分钟
 *
 * @author HKD Exchange
 */
@Configuration
@EnableCaching
public class CacheConfig {

    /**
     * Caffeine缓存管理器
     */
    @Bean
    public CacheManager caffeineCacheManager() {
        CaffeineCacheManager cacheManager = new CaffeineCacheManager();
        cacheManager.setCaffeine(Caffeine.newBuilder()
                .maximumSize(10000)
                .expireAfterWrite(10, TimeUnit.SECONDS)
                .recordStats());
        return cacheManager;
    }

    /**
     * 余额缓存（短TTL）
     */
    @Bean
    public Caffeine<Object, Object> balanceCaffeine() {
        return Caffeine.newBuilder()
                .maximumSize(50000)
                .expireAfterWrite(10, TimeUnit.SECONDS)
                .recordStats();
    }

    /**
     * 账户信息缓存（长TTL）
     */
    @Bean
    public Caffeine<Object, Object> accountCaffeine() {
        return Caffeine.newBuilder()
                .maximumSize(10000)
                .expireAfterWrite(5, TimeUnit.MINUTES)
                .recordStats();
    }
}
