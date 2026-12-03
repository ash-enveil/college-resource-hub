package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.common.Statuses;
import com.college.reshub.config.AppProperties;
import com.college.reshub.entity.Resource;
import com.college.reshub.mapper.ResourceMapper;
import com.college.reshub.security.LoginUser;
import com.fasterxml.jackson.annotation.JsonProperty;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

/**
 * 推荐入口：优先调用 Python 物品协同过滤服务，超时/异常/空结果时自动降级到热门榜单。
 */
@Slf4j
@Service
public class RecommendService {

    private static final int MAX_TOP_N = 50;

    private final ResourceMapper resourceMapper;
    private final ResourceService resourceService;
    private final RecommendCache cache;
    private final AppProperties properties;
    private final RestClient restClient;

    public RecommendService(ResourceMapper resourceMapper, ResourceService resourceService,
                            RecommendCache cache, AppProperties properties) {
        this.resourceMapper = resourceMapper;
        this.resourceService = resourceService;
        this.cache = cache;
        this.properties = properties;

        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(properties.getRecommend().getConnectTimeoutMs());
        factory.setReadTimeout(properties.getRecommend().getReadTimeoutMs());
        this.restClient = RestClient.builder()
                .baseUrl(properties.getRecommend().getBaseUrl())
                .requestFactory(factory)
                .build();
    }

    public RecommendResult recommend(LoginUser user, Integer topN) {
        long start = System.currentTimeMillis();
        int size = topN == null ? properties.getRecommend().getTopN()
                : Math.min(MAX_TOP_N, Math.max(1, topN));

        if (resourceService.countBehaviors(user.id()) == 0) {
            return new RecommendResult(hot(size), "cold-start-hot", elapsed(start), Map.of());
        }

        var cached = cache.user(user.id(), size);
        if (cached.isPresent()) {
            return new RecommendResult(cached.get(), "cf-cache", elapsed(start), Map.of());
        }

        try {
            RecommendResponse response = restClient.post()
                    .uri("/recommend")
                    .body(Map.of("user_id", user.id(), "top_n", size))
                    .retrieve()
                    .body(RecommendResponse.class);

            List<Resource> items = mapResources(response);
            if (items.isEmpty()) {
                return new RecommendResult(hot(size), "fallback-empty", elapsed(start), Map.of());
            }
            cache.putUser(user.id(), size, items);
            return new RecommendResult(items, "cf", elapsed(start), scoreMap(response));
        } catch (Exception e) {
            log.warn("recommend service unavailable, fallback to hot list: {}", e.getMessage());
            return new RecommendResult(hot(size), "fallback-error", elapsed(start), Map.of());
        }
    }

    private List<Resource> hot(int size) {
        return cache.hot(size).orElseGet(() -> {
            List<Resource> resources = resourceService.hot(size);
            cache.putHot(size, resources);
            return resources;
        });
    }

    /**
     * 按推荐服务返回的顺序回填资源实体，并过滤掉已下架/未通过审核的条目。
     */
    private List<Resource> mapResources(RecommendResponse response) {
        List<RecommendResponse.Item> items = response == null ? null : response.items();
        if (items == null || items.isEmpty()) {
            return List.of();
        }
        List<Long> ids = items.stream()
                .filter(Objects::nonNull)
                .map(RecommendResponse.Item::resourceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList();
        if (ids.isEmpty()) {
            return List.of();
        }
        Map<Long, Integer> order = new HashMap<>(ids.size() * 2);
        for (int i = 0; i < ids.size(); i++) {
            order.put(ids.get(i), i);
        }
        List<Resource> found = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .in(Resource::getId, ids)
                .eq(Resource::getAuditStatus, Statuses.APPROVED)
                .eq(Resource::getShelfStatus, Statuses.SHELF_ON));
        List<Resource> ordered = new ArrayList<>(found);
        ordered.sort(Comparator.comparingInt(resource -> order.getOrDefault(resource.getId(), Integer.MAX_VALUE)));
        return ordered;
    }

    private Map<Long, Double> scoreMap(RecommendResponse response) {
        Map<Long, Double> scores = new LinkedHashMap<>();
        if (response == null || response.items() == null) {
            return scores;
        }
        for (RecommendResponse.Item item : response.items()) {
            if (item != null && item.resourceId() != null && item.score() != null) {
                scores.put(item.resourceId(), item.score());
            }
        }
        return scores;
    }

    private int elapsed(long start) {
        return (int) (System.currentTimeMillis() - start);
    }

    public record RecommendResult(List<Resource> items, String source, int costMs, Map<Long, Double> scores) {
    }

    public record RecommendResponse(List<Item> items, String source) {
        public record Item(@JsonProperty("resource_id") Long resourceId, Double score) {
        }
    }
}
