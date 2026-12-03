package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.config.AppProperties;
import com.college.reshub.entity.Resource;
import com.college.reshub.mapper.ResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * 基于标题 + 标签的轻量文本相似度：字符二元组余弦 + 标签 Jaccard。
 * 只做“疑似重复”提示，最终由管理员人工确认。
 */
@Service
@RequiredArgsConstructor
public class SimilarityService {

    private final ResourceMapper resourceMapper;
    private final AppProperties properties;

    public List<Hit> similarTo(Long resourceId, int limit) {
        Resource target = resourceMapper.selectById(resourceId);
        if (target == null) {
            return List.of();
        }
        List<Resource> candidates = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .ne(Resource::getId, resourceId)
                .eq(Resource::getType, target.getType())
                .orderByDesc(Resource::getCreatedAt)
                .last("LIMIT " + Math.max(1, properties.getSimilarity().getCandidateLimit())));
        return rank(target.getTitle(), target.getTags(), candidates, limit);
    }

    /**
     * 上传前查重：教师输入标题/标签时即可看到疑似重复，减少先传后审的返工。
     */
    public List<Hit> hint(String title, String tags, String type, Long excludeId, int limit) {
        if (title == null || title.isBlank()) {
            return List.of();
        }
        List<Resource> candidates = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(type != null && !type.isBlank(), Resource::getType, type == null ? null : type.toUpperCase(Locale.ROOT))
                .ne(excludeId != null, Resource::getId, excludeId)
                .orderByDesc(Resource::getCreatedAt)
                .last("LIMIT " + Math.max(1, properties.getSimilarity().getCandidateLimit())));
        return rank(title, tags, candidates, limit);
    }

    private List<Hit> rank(String title, String tags, List<Resource> candidates, int limit) {
        double threshold = properties.getSimilarity().getThreshold();
        Set<String> tagSet = tagSet(tags);

        List<Hit> hits = new ArrayList<>();
        for (Resource candidate : candidates) {
            double titleScore = titleScore(title, candidate.getTitle());
            double tagScore = tagScore(tags, candidate.getTags());
            double score = combine(titleScore, tagScore, tagSet.isEmpty());
            if (score >= threshold) {
                hits.add(new Hit(candidate.getId(), candidate.getTitle(), round(score),
                        "标题相似度 " + round(titleScore) + "，标签重合度 " + round(tagScore)));
            }
        }
        hits.sort((a, b) -> Double.compare(b.score(), a.score()));
        return hits.stream().limit(Math.max(1, limit)).toList();
    }

    /**
     * 供上传提示、单元测试直接调用：标题余弦 0.65 + 标签 Jaccard 0.35。
     */
    public double score(String titleA, String tagsA, String titleB, String tagsB) {
        double titleScore = titleScore(titleA, titleB);
        double tagScore = tagScore(tagsA, tagsB);
        return combine(titleScore, tagScore, tagSet(tagsA).isEmpty() || tagSet(tagsB).isEmpty());
    }

    private double titleScore(String a, String b) {
        return cosine(bigrams(normalize(a)), bigrams(normalize(b)));
    }

    private double tagScore(String a, String b) {
        return jaccard(tagSet(a), tagSet(b));
    }

    private double combine(double titleScore, double tagScore, boolean tagsMissing) {
        return tagsMissing ? titleScore : titleScore * 0.65 + tagScore * 0.35;
    }

    // ---------- 文本处理 ----------

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return text.toLowerCase(Locale.ROOT).replaceAll("[^\\p{IsHan}a-z0-9]", "");
    }

    private Map<String, Integer> bigrams(String text) {
        Map<String, Integer> grams = new HashMap<>();
        if (text.length() < 2) {
            if (!text.isEmpty()) {
                grams.put(text, 1);
            }
            return grams;
        }
        for (int i = 0; i < text.length() - 1; i++) {
            String gram = text.substring(i, i + 2);
            grams.merge(gram, 1, Integer::sum);
        }
        return grams;
    }

    private double cosine(Map<String, Integer> a, Map<String, Integer> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        double dot = 0;
        for (Map.Entry<String, Integer> entry : a.entrySet()) {
            Integer other = b.get(entry.getKey());
            if (other != null) {
                dot += entry.getValue() * other;
            }
        }
        double normA = Math.sqrt(a.values().stream().mapToDouble(v -> v * v).sum());
        double normB = Math.sqrt(b.values().stream().mapToDouble(v -> v * v).sum());
        return normA == 0 || normB == 0 ? 0 : dot / (normA * normB);
    }

    private Set<String> tagSet(String tags) {
        Set<String> set = new HashSet<>();
        if (tags == null || tags.isBlank()) {
            return set;
        }
        for (String tag : tags.split("[,，;；、]+")) {
            if (!tag.isBlank()) {
                set.add(tag.trim().toLowerCase(Locale.ROOT));
            }
        }
        return set;
    }

    private double jaccard(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        Set<String> intersection = new HashSet<>(a);
        intersection.retainAll(b);
        Set<String> union = new HashSet<>(a);
        union.addAll(b);
        return (double) intersection.size() / union.size();
    }

    private double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    public record Hit(Long resourceId, String title, double score, String reason) {
    }
}
