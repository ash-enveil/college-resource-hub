package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.common.BizException;
import com.college.reshub.common.Enums;
import com.college.reshub.entity.CompetitionCategory;
import com.college.reshub.entity.Course;
import com.college.reshub.entity.Resource;
import com.college.reshub.mapper.CompetitionCategoryMapper;
import com.college.reshub.mapper.CourseMapper;
import com.college.reshub.mapper.ResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * 竞赛备赛专区：按竞赛分类聚合通知、真题、讲义、获奖案例，并关联课程方向。
 */
@Service
@RequiredArgsConstructor
public class CompetitionService {

    private final CompetitionCategoryMapper competitionMapper;
    private final CourseMapper courseMapper;
    private final ResourceMapper resourceMapper;

    public List<Map<String, Object>> overview() {
        List<CompetitionCategory> categories = competitionMapper.selectList(
                Wrappers.<CompetitionCategory>lambdaQuery().orderByAsc(CompetitionCategory::getId));
        List<Resource> resources = visibleCompetitionResources();
        Map<Long, List<Resource>> grouped = new java.util.HashMap<>();
        for (Resource resource : resources) {
            if (resource.getCompetitionCategoryId() != null) {
                grouped.computeIfAbsent(resource.getCompetitionCategoryId(), k -> new ArrayList<>()).add(resource);
            }
        }
        Map<Long, String> courseNames = courseNames();

        List<Map<String, Object>> rows = new ArrayList<>();
        for (CompetitionCategory category : categories) {
            List<Resource> items = grouped.getOrDefault(category.getId(), List.of());
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("id", category.getId());
            row.put("name", category.getName());
            row.put("level", category.getLevel());
            row.put("description", category.getDescription());
            row.put("courseDirectionId", category.getCourseDirectionId());
            row.put("courseDirectionName", courseNames.get(category.getCourseDirectionId()));
            row.put("resourceCount", items.size());
            row.put("viewTotal", sum(items, Resource::getViewCount));
            row.put("downloadTotal", sum(items, Resource::getDownloadCount));
            rows.add(row);
        }
        rows.sort((a, b) -> Integer.compare((Integer) b.get("resourceCount"), (Integer) a.get("resourceCount")));
        return rows;
    }

    public Map<String, Object> zone(Long id) {
        CompetitionCategory category = competitionMapper.selectById(id);
        if (category == null) {
            throw BizException.notFound("竞赛分类不存在");
        }
        List<Resource> items = visibleCompetitionResources().stream()
                .filter(r -> id.equals(r.getCompetitionCategoryId()))
                .sorted(Comparator.comparing(Resource::getCreatedAt).reversed())
                .toList();

        Map<String, Integer> categoryCount = new LinkedHashMap<>();
        for (Enums.Category value : Enums.Category.values()) {
            categoryCount.put(value.name(), 0);
        }
        for (Resource item : items) {
            categoryCount.merge(item.getCategory(), 1, Integer::sum);
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("category", category);
        data.put("courseDirectionName", courseNames().get(category.getCourseDirectionId()));
        data.put("resourceCount", items.size());
        data.put("viewTotal", sum(items, Resource::getViewCount));
        data.put("downloadTotal", sum(items, Resource::getDownloadCount));
        data.put("favoriteTotal", sum(items, Resource::getFavoriteCount));
        data.put("categoryBreakdown", categoryCount);
        data.put("resources", items.stream().limit(20).toList());
        return data;
    }

    private List<Resource> visibleCompetitionResources() {
        return resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getType, "COMPETITION")
                .eq(Resource::getAuditStatus, "APPROVED")
                .eq(Resource::getShelfStatus, "ON")
                .orderByDesc(Resource::getCreatedAt));
    }

    private Map<Long, String> courseNames() {
        Map<Long, String> names = new java.util.HashMap<>();
        for (Course course : courseMapper.selectList(null)) {
            names.put(course.getId(), course.getName());
        }
        return names;
    }

    private int sum(List<Resource> items, java.util.function.Function<Resource, Integer> getter) {
        return items.stream().mapToInt(r -> {
            Integer value = getter.apply(r);
            return value == null ? 0 : value;
        }).sum();
    }
}
