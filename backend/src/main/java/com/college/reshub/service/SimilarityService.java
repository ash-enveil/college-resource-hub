package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.config.AppProperties;
import com.college.reshub.entity.Resource;
import com.college.reshub.mapper.ResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Pattern;

/**
 * 基于标题 + 标签的轻量文本相似度：字符二元组余弦 + 标签 Jaccard。
 * 只做“疑似重复”提示，最终由管理员人工确认。
 */
@Service
@RequiredArgsConstructor
public class SimilarityService {

    /** 归一化时保留汉字、小写字母与数字 */
    private static final Pattern NOISE = Pattern.compile("[^\\p{IsHan}a-z0-9]");
    /** 标签分隔符：中英文逗号、分号与顿号 */
    private static final Pattern TAG_SEPARATOR = Pattern.compile("[,，;；、]+");

    private static final double TITLE_WEIGHT = 0.65;
    private static final double TAG_WEIGHT = 0.35;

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
                .last("LIMIT " + candidateLimit()));
        return rank(target.getTitle(), target.getTags(), candidates, limit);
    }

    /**
     * 上传前查重：教师输入标题/标签时即可看到疑似重复，减少先传后审的返工。
     */
    public List<Hit> hint(String title, String tags, String type, Long excludeId, int limit) {
        if (title == null || title.isBlank()) {
            return List.of();
        }
        // 与原实现保持一致：仅有空白字符时不加类型过滤，非空则原样转大写（不做 trim）
        String normalizedType = type == null || type.isBlank() ? null : type.toUpperCase(Locale.ROOT);
        List<Resource> candidates = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(normalizedType != null, Resource::getType, normalizedType)
                .ne(excludeId != null, Resource::getId, excludeId)
                .orderByDesc(Resource::getCreatedAt)
                .last("LIMIT " + candidateLimit()));
        return rank(title, tags, candidates, limit);
    }

    /**
     * 供上传提示、单元测试直接调用：标题余弦 0.65 + 标签 Jaccard 0.35。
     */
    public double score(String titleA, String tagsA, String titleB, String tagsB) {
        TextVector vectorA = vectorOf(titleA);
        TextVector vectorB = vectorOf(titleB);
        Set<String> tagSetA = tagSet(tagsA);
        Set<String> tagSetB = tagSet(tagsB);
        return combine(cosine(vectorA, vectorB), jaccard(tagSetA, tagSetB),
                tagSetA.isEmpty() || tagSetB.isEmpty());
    }

    /**
     * 候选集打分：待查标题只在循环外向量化一次，避免每个候选都重复分词。
     */
    private List<Hit> rank(String title, String tags, List<Resource> candidates, int limit) {
        double threshold = properties.getSimilarity().getThreshold();
        TextVector queryVector = vectorOf(title);
        Set<String> queryTags = tagSet(tags);
        boolean tagsMissing = queryTags.isEmpty();

        List<Hit> hits = new ArrayList<>();
        for (Resource candidate : candidates) {
            double titleScore = cosine(queryVector, vectorOf(candidate.getTitle()));
            double tagScore = jaccard(queryTags, tagSet(candidate.getTags()));
            double score = combine(titleScore, tagScore, tagsMissing);
            if (score >= threshold) {
                hits.add(new Hit(candidate.getId(), candidate.getTitle(), round(score),
                        "标题相似度 " + round(titleScore) + "，标签重合度 " + round(tagScore)));
            }
        }
        hits.sort(Comparator.comparingDouble(Hit::score).reversed());
        return hits.stream().limit(Math.max(1, limit)).toList();
    }

    private double combine(double titleScore, double tagScore, boolean tagsMissing) {
        return tagsMissing ? titleScore : titleScore * TITLE_WEIGHT + tagScore * TAG_WEIGHT;
    }

    // ---------- 文本处理 ----------

    private String normalize(String text) {
        if (text == null) {
            return "";
        }
        return NOISE.matcher(text.toLowerCase(Locale.ROOT)).replaceAll("");
    }

    /**
     * 标题向量：二元组词频 + 向量模长。模长随向量一起算好，余弦相似度无需重复遍历。
     */
    private TextVector vectorOf(String text) {
        Map<String, Integer> grams = bigrams(normalize(text));
        double squareSum = 0;
        for (Integer count : grams.values()) {
            squareSum += (double) count * count;
        }
        return new TextVector(grams, Math.sqrt(squareSum));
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
            grams.merge(text.substring(i, i + 2), 1, Integer::sum);
        }
        return grams;
    }

    private double cosine(TextVector a, TextVector b) {
        if (a.grams().isEmpty() || b.grams().isEmpty() || a.norm() == 0 || b.norm() == 0) {
            return 0;
        }
        // 用较小的一侧遍历，减少 Map 查询次数
        TextVector smaller = a.grams().size() <= b.grams().size() ? a : b;
        TextVector larger = smaller == a ? b : a;
        double dot = 0;
        for (Map.Entry<String, Integer> entry : smaller.grams().entrySet()) {
            Integer other = larger.grams().get(entry.getKey());
            if (other != null) {
                dot += entry.getValue() * other;
            }
        }
        return dot / (a.norm() * b.norm());
    }

    private Set<String> tagSet(String tags) {
        if (tags == null || tags.isBlank()) {
            return Set.of();
        }
        Set<String> set = new HashSet<>();
        for (String tag : TAG_SEPARATOR.split(tags)) {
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
        Set<String> smaller = a.size() <= b.size() ? a : b;
        Set<String> larger = smaller == a ? b : a;
        int intersection = 0;
        for (String tag : smaller) {
            if (larger.contains(tag)) {
                intersection++;
            }
        }
        if (intersection == 0) {
            return 0;
        }
        // |A∪B| = |A| + |B| - |A∩B|，省去构建并集集合
        return (double) intersection / (a.size() + b.size() - intersection);
    }

    private int candidateLimit() {
        return Math.max(1, properties.getSimilarity().getCandidateLimit());
    }

    private double round(double value) {
        return Math.round(value * 100) / 100.0;
    }

    /** 文本向量：词频表 + 模长 */
    private record TextVector(Map<String, Integer> grams, double norm) {
    }

    public record Hit(Long resourceId, String title, double score, String reason) {
    }
}
