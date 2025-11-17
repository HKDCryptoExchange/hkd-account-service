package com.hkd.exchange.account.service;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.cache.Cache;
import org.springframework.cache.CacheManager;
import org.springframework.data.redis.core.RedisTemplate;
import org.springframework.stereotype.Service;

import java.util.concurrent.TimeUnit;

/**
 * 缓存服务
 *
 * 二级缓存实现：
 * 1. 先查本地缓存（Caffeine）
 * 2. 本地缓存未命中，查Redis
 * 3. Redis未命中，查数据库并回写缓存
 *
 * @author HKD Exchange
 */
@Slf4j
@Service
@RequiredArgsConstructor
public class CacheService {

    private final CacheManager cacheManager;
    private final RedisTemplate<String, Object> redisTemplate;

    /**
     * 清除余额缓存
     *
     * @param userId 用户ID
     * @param currency 币种
     */
    public void evictBalanceCache(Long userId, String currency) {
        String cacheKey = userId + ":" + currency;

        // 清除Caffeine本地缓存
        Cache cache = cacheManager.getCache("balance-cache");
        if (cache != null) {
            cache.evict(cacheKey);
            log.debug("清除本地余额缓存: {}", cacheKey);
        }

        // 清除Redis缓存
        String redisKey = "balance-cache::" + cacheKey;
        redisTemplate.delete(redisKey);
        log.debug("清除Redis余额缓存: {}", redisKey);
    }

    /**
     * 清除用户所有余额缓存
     *
     * @param userId 用户ID
     */
    public void evictAllBalanceCacheForUser(Long userId) {
        // Redis通配符删除
        String pattern = "balance-cache::" + userId + ":*";
        var keys = redisTemplate.keys(pattern);
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
            log.info("清除用户所有Redis余额缓存: userId={}, count={}", userId, keys.size());
        }

        // 注意：Caffeine本地缓存无法通配符删除，只能等待过期
        log.debug("Caffeine本地缓存将在TTL后自动过期");
    }

    /**
     * 预热余额缓存
     *
     * @param userId 用户ID
     * @param currency 币种
     * @param balance 余额数据
     */
    public void warmupBalanceCache(Long userId, String currency, Object balance) {
        String cacheKey = userId + ":" + currency;

        // 写入Caffeine本地缓存
        Cache cache = cacheManager.getCache("balance-cache");
        if (cache != null) {
            cache.put(cacheKey, balance);
            log.debug("预热本地余额缓存: {}", cacheKey);
        }

        // 写入Redis缓存
        String redisKey = "balance-cache::" + cacheKey;
        redisTemplate.opsForValue().set(redisKey, balance, 10, TimeUnit.SECONDS);
        log.debug("预热Redis余额缓存: {}", redisKey);
    }

    /**
     * 清除账户缓存
     *
     * @param userId 用户ID
     * @param currency 币种
     */
    public void evictAccountCache(Long userId, String currency) {
        String cacheKey = userId + ":" + currency;

        Cache cache = cacheManager.getCache("account-cache");
        if (cache != null) {
            cache.evict(cacheKey);
        }

        String redisKey = "account-cache::" + cacheKey;
        redisTemplate.delete(redisKey);

        log.debug("清除账户缓存: {}", cacheKey);
    }

    /**
     * 清除所有缓存（谨慎使用）
     */
    public void evictAllCaches() {
        cacheManager.getCacheNames().forEach(cacheName -> {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                cache.clear();
            }
        });

        // 清除Redis所有缓存
        var keys = redisTemplate.keys("*-cache::*");
        if (keys != null && !keys.isEmpty()) {
            redisTemplate.delete(keys);
        }

        log.warn("已清除所有缓存");
    }

    /**
     * 获取缓存统计信息
     */
    public String getCacheStats() {
        StringBuilder stats = new StringBuilder();
        stats.append("缓存统计信息:\n");

        cacheManager.getCacheNames().forEach(cacheName -> {
            Cache cache = cacheManager.getCache(cacheName);
            if (cache != null) {
                stats.append(String.format("- %s: Native Cache Type = %s\n",
                        cacheName, cache.getNativeCache().getClass().getSimpleName()));
            }
        });

        return stats.toString();
    }
}
