package com.college.reshub.service;

import com.college.reshub.config.AppProperties;
import com.college.reshub.entity.Resource;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * 推荐结果本地缓存：
 * - 热门榜按条数缓存，减少高频统计查询；
 * - 用户推荐短时缓存，用户产生新行为时立即失效，保证演示与真实使用的一致性。
 */
@Component
public class RecommendCache {

    private static final int HOT_CACHE_SIZE = 32;
    private static final int USER_CACHE_SIZE = 2000;

    private final Cache<String, List<Resource>> hotCache;
    private final Cache<String, List<Resource>> userCache;

    public RecommendCache(AppProperties properties) {
        this.hotCache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(1, properties.getCache().getHotSeconds())))
                .maximumSize(HOT_CACHE_SIZE)
                .build();
        this.userCache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(1, properties.getCache().getRecommendSeconds())))
                .maximumSize(USER_CACHE_SIZE)
                .build();
    }

    public Optional<List<Resource>> hot(int size) {
        return Optional.ofNullable(hotCache.getIfPresent(hotKey(size)));
    }

    public void putHot(int size, List<Resource> resources) {
        hotCache.put(hotKey(size), resources);
    }

    public Optional<List<Resource>> user(Long userId, int size) {
        return Optional.ofNullable(userCache.getIfPresent(userKey(userId, size)));
    }

    public void putUser(Long userId, int size, List<Resource> resources) {
        userCache.put(userKey(userId, size), resources);
    }

    /**
     * 用户新增/取消行为后失效其全部推荐缓存，并清空热门榜（热度排序已变化）。
     */
    public void evictUser(Long userId) {
        String prefix = userId + ":";
        userCache.asMap().keySet().removeIf(key -> key.startsWith(prefix));
        hotCache.invalidateAll();
    }

    public String stats() {
        return "hot=" + hotCache.estimatedSize() + ", user=" + userCache.estimatedSize();
    }

    private String hotKey(int size) {
        return "hot:" + size;
    }

    private String userKey(Long userId, int size) {
        return userId + ":" + size;
    }
}
