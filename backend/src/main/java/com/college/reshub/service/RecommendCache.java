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

    private final Cache<String, List<Resource>> hotCache;
    private final Cache<String, List<Resource>> userCache;

    public RecommendCache(AppProperties properties) {
        this.hotCache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(1, properties.getCache().getHotSeconds())))
                .maximumSize(32)
                .build();
        this.userCache = Caffeine.newBuilder()
                .expireAfterWrite(Duration.ofSeconds(Math.max(1, properties.getCache().getRecommendSeconds())))
                .maximumSize(2000)
                .build();
    }

    public Optional<List<Resource>> hot(int size) {
        return Optional.ofNullable(hotCache.getIfPresent("hot:" + size));
    }

    public void putHot(int size, List<Resource> resources) {
        hotCache.put("hot:" + size, resources);
    }

    public Optional<List<Resource>> user(Long userId, int size) {
        return Optional.ofNullable(userCache.getIfPresent(userId + ":" + size));
    }

    public void putUser(Long userId, int size, List<Resource> resources) {
        userCache.put(userId + ":" + size, resources);
    }

    public void evictUser(Long userId) {
        String prefix = userId + ":";
        for (String key : userCache.asMap().keySet()) {
            if (key.startsWith(prefix)) {
                userCache.invalidate(key);
            }
        }
        // 行为变化会影响热门榜排序，直接整体失效更简单可靠
        hotCache.invalidateAll();
    }

    public String stats() {
        return "hot=" + hotCache.estimatedSize() + ", user=" + userCache.estimatedSize();
    }
}
