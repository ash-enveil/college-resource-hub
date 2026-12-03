package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.common.BizException;
import com.college.reshub.common.Enums;
import com.college.reshub.common.Statuses;
import com.college.reshub.entity.CompetitionCategory;
import com.college.reshub.entity.Course;
import com.college.reshub.entity.Resource;
import com.college.reshub.mapper.CompetitionCategoryMapper;
import com.college.reshub.mapper.CourseMapper;
import com.college.reshub.mapper.ResourceMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * 竞赛备赛专区：按竞赛分类聚合通知、真题、讲义、获奖案例，并关联课程方向。
 */
@Service
@RequiredArgsConstructor
public class CompetitionService {

    /** 专区详情最多返回的资源条数，前端列表够用即可 */
    private static final int ZONE_RESOURCE_LIMIT = 20;

    private final CompetitionCategoryMapper competitionMapper;
    private final CourseMapper courseMapper;
    private final ResourceMapper resourceMapper;

    public List<Map<String, Object>> overview() {
        List<CompetitionCategory> categories = competitionMapper.selectList(
                Wrappers.<CompetitionCategory>lambdaQuery().orderByAsc(CompetitionCategory::getId));
        List<Resource> resources = visibleCompetitionResources(null);
        Map<Long, List<Resource>> grouped = groupByCompetition(resources);
        Map<Long, String> courseNames = courseNames();

        List<Map<String, Object>> rows = new ArrayList<>(categories.size());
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
        List<Resource> items = visibleCompetitionResources(id);

        Map<String, Integer> categoryCount = new LinkedHashMap<>();
        for (Enums.Category value : Enums.Category.values()) {
            categoryCount.put(value.name(), 0);
        }
        for (Resource item : items) {
            if (item.getCategory() != null) {
                categoryCount.merge(item.getCategory(), 1, Integer::sum);
            }
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("category", category);
        data.put("courseDirectionName", category.getCourseDirectionId() == null
                ? null : courseName(category.getCourseDirectionId()));
        data.put("resourceCount", items.size());
        data.put("viewTotal", sum(items, Resource::getViewCount));
        data.put("downloadTotal", sum(items, Resource::getDownloadCount));
        data.put("favoriteTotal", sum(items, Resource::getFavoriteCount));
        data.put("categoryBreakdown", categoryCount);
        data.put("resources", items.stream().limit(ZONE_RESOURCE_LIMIT).toList());
        return data;
    }

    /**
     * 已上架的竞赛资料；传 categoryId 时只取该分类，避免把全量数据搬到内存里筛。
     */
    private List<Resource> visibleCompetitionResources(Long categoryId) {
        return resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getType, Statuses.TYPE_COMPETITION)
                .eq(Resource::getAuditStatus, Statuses.APPROVED)
                .eq(Resource::getShelfStatus, Statuses.SHELF_ON)
                .eq(categoryId != null, Resource::getCompetitionCategoryId, categoryId)
                .orderByDesc(Resource::getCreatedAt));
    }

    private Map<Long, List<Resource>> groupByCompetition(List<Resource> resources) {
        Map<Long, List<Resource>> grouped = new LinkedHashMap<>();
        for (Resource resource : resources) {
            if (resource.getCompetitionCategoryId() != null) {
                grouped.computeIfAbsent(resource.getCompetitionCategoryId(), key -> new ArrayList<>()).add(resource);
            }
        }
        return grouped;
    }

    private Map<Long, String> courseNames() {
        Map<Long, String> names = new LinkedHashMap<>();
        for (Course course : courseMapper.selectList(null)) {
            names.put(course.getId(), course.getName());
        }
        return names;
    }

    private String courseName(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        return course == null ? null : course.getName();
    }

    private int sum(List<Resource> items, Function<Resource, Integer> getter) {
        int total = 0;
        for (Resource item : items) {
            Integer value = getter.apply(item);
            total += value == null ? 0 : value;
        }
        return total;
    }
}
