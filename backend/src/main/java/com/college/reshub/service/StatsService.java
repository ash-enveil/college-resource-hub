package com.college.reshub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.entity.CompetitionCategory;
import com.college.reshub.entity.Course;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.entity.Resource;
import com.college.reshub.entity.SysUser;
import com.college.reshub.entity.UserBehavior;
import com.college.reshub.mapper.CompetitionCategoryMapper;
import com.college.reshub.mapper.CourseMapper;
import com.college.reshub.mapper.ExternalLinkMapper;
import com.college.reshub.mapper.ResourceMapper;
import com.college.reshub.mapper.SysUserMapper;
import com.college.reshub.mapper.UserBehaviorMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class StatsService {

    private final ResourceMapper resourceMapper;
    private final CourseMapper courseMapper;
    private final CompetitionCategoryMapper competitionMapper;
    private final ExternalLinkMapper linkMapper;
    private final SysUserMapper userMapper;
    private final UserBehaviorMapper behaviorMapper;

    public Map<String, Object> overview() {
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resourceTotal", resourceMapper.selectCount(null));
        data.put("teachingTotal", countType("TEACHING"));
        data.put("competitionTotal", countType("COMPETITION"));
        data.put("pendingAudit", countStatus("PENDING"));
        data.put("approvedTotal", countStatus("APPROVED"));
        data.put("onShelfTotal", resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getShelfStatus, "ON")));
        data.put("courseTotal", courseMapper.selectCount(null));
        data.put("competitionCategoryTotal", competitionMapper.selectCount(null));
        data.put("userTotal", userMapper.selectCount(Wrappers.<SysUser>lambdaQuery().eq(SysUser::getStatus, "ACTIVE")));
        data.put("externalLinkTotal", linkMapper.selectCount(null));
        data.put("viewTotal", sum("view_count"));
        data.put("downloadTotal", sum("download_count"));
        data.put("favoriteTotal", sum("favorite_count"));
        data.put("linkApproved", linkMapper.selectCount(Wrappers.<ExternalLink>lambdaQuery()
                .eq(ExternalLink::getStatus, "APPROVED")));
        data.put("linkPending", linkMapper.selectCount(Wrappers.<ExternalLink>lambdaQuery()
                .eq(ExternalLink::getStatus, "PENDING")));
        return data;
    }

    public List<Map<String, Object>> dailyUploads(int days) {
        int span = Math.min(90, Math.max(1, days));
        LocalDate from = LocalDate.now().minusDays(span - 1L);
        List<Resource> resources = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .select(Resource::getId, Resource::getCreatedAt)
                .ge(Resource::getCreatedAt, from.atStartOfDay()));

        Map<LocalDate, Integer> counter = new TreeMap<>();
        for (int i = 0; i < span; i++) {
            counter.put(from.plusDays(i), 0);
        }
        for (Resource resource : resources) {
            LocalDateTime createdAt = resource.getCreatedAt();
            if (createdAt != null) {
                counter.computeIfPresent(createdAt.toLocalDate(), (k, v) -> v + 1);
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        counter.forEach((date, count) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", date.toString());
            item.put("count", count);
            trend.add(item);
        });
        return trend;
    }

    /**
     * 行为趋势：按天统计浏览/下载/收藏，供答辩展示“资源使用情况”。
     */
    public List<Map<String, Object>> behaviorTrend(int days) {
        int span = Math.min(90, Math.max(1, days));
        LocalDate from = LocalDate.now().minusDays(span - 1L);
        List<UserBehavior> behaviors = behaviorMapper.selectList(Wrappers.<UserBehavior>lambdaQuery()
                .ge(UserBehavior::getCreatedAt, from.atStartOfDay()));

        Map<LocalDate, Map<String, Integer>> counter = new TreeMap<>();
        for (int i = 0; i < span; i++) {
            Map<String, Integer> row = new LinkedHashMap<>();
            row.put("VIEW", 0);
            row.put("DOWNLOAD", 0);
            row.put("FAVORITE", 0);
            counter.put(from.plusDays(i), row);
        }
        for (UserBehavior behavior : behaviors) {
            if (behavior.getCreatedAt() == null) {
                continue;
            }
            Map<String, Integer> row = counter.get(behavior.getCreatedAt().toLocalDate());
            if (row != null && row.containsKey(behavior.getBehaviorType())) {
                row.merge(behavior.getBehaviorType(), 1, Integer::sum);
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>();
        counter.forEach((date, row) -> {
            Map<String, Object> item = new LinkedHashMap<>();
            item.put("date", date.toString());
            item.putAll(row);
            trend.add(item);
        });
        return trend;
    }

    public List<Map<String, Object>> byCourse(int limit) {
        List<Course> courses = courseMapper.selectList(Wrappers.<Course>lambdaQuery().orderByAsc(Course::getId));
        List<Resource> resources = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getType, "TEACHING")
                .isNotNull(Resource::getCourseId));
        Map<Long, List<Resource>> grouped = resources.stream()
                .filter(r -> r.getCourseId() != null)
                .collect(Collectors.groupingBy(Resource::getCourseId));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Course course : courses) {
            List<Resource> items = grouped.getOrDefault(course.getId(), List.of());
            if (items.isEmpty()) {
                continue;
            }
            rows.add(activityRow(course.getId(), course.getName(), items));
        }
        rows.sort((a, b) -> Long.compare((Long) b.get("resourceCount"), (Long) a.get("resourceCount")));
        return rows.stream().limit(clamp(limit)).toList();
    }

    public List<Map<String, Object>> byCompetition(int limit) {
        List<CompetitionCategory> categories = competitionMapper.selectList(
                Wrappers.<CompetitionCategory>lambdaQuery().orderByAsc(CompetitionCategory::getId));
        List<Resource> resources = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getType, "COMPETITION")
                .isNotNull(Resource::getCompetitionCategoryId));
        Map<Long, List<Resource>> grouped = resources.stream()
                .filter(r -> r.getCompetitionCategoryId() != null)
                .collect(Collectors.groupingBy(Resource::getCompetitionCategoryId));

        List<Map<String, Object>> rows = new ArrayList<>();
        for (CompetitionCategory category : categories) {
            List<Resource> items = grouped.getOrDefault(category.getId(), List.of());
            if (items.isEmpty()) {
                continue;
            }
            rows.add(activityRow(category.getId(), category.getName(), items));
        }
        rows.sort((a, b) -> Long.compare((Long) b.get("resourceCount"), (Long) a.get("resourceCount")));
        return rows.stream().limit(clamp(limit)).toList();
    }

    public List<Map<String, Object>> topResources(int limit) {
        List<Resource> resources = resourceMapper.selectList(new QueryWrapper<Resource>()
                .eq("audit_status", "APPROVED")
                .eq("shelf_status", "ON")
                .last("ORDER BY (view_count + download_count * 3 + favorite_count * 2) DESC LIMIT " + clamp(limit)));
        return resources.stream().map(this::toActivityRow).toList();
    }

    public List<Map<String, Object>> lowActivityResources(int limit) {
        List<Resource> resources = resourceMapper.selectList(new QueryWrapper<Resource>()
                .eq("audit_status", "APPROVED")
                .eq("shelf_status", "ON")
                .last("ORDER BY (view_count + download_count * 3 + favorite_count * 2) ASC LIMIT " + clamp(limit)));
        return resources.stream().map(this::toActivityRow).toList();
    }

    /**
     * 低活跃清单导出：带 UTF-8 BOM，Excel 直接打开不乱码。
     */
    public String lowActivityCsv(int limit) {
        StringBuilder csv = new StringBuilder("\uFEFF");
        csv.append("资源ID,标题,类型,类别,浏览,下载,收藏,活跃度,创建时间\n");
        for (Map<String, Object> row : lowActivityResources(limit)) {
            csv.append(row.get("id")).append(',')
                    .append(escape(String.valueOf(row.get("title")))).append(',')
                    .append(row.get("type")).append(',')
                    .append(row.get("category")).append(',')
                    .append(row.get("viewCount")).append(',')
                    .append(row.get("downloadCount")).append(',')
                    .append(row.get("favoriteCount")).append(',')
                    .append(row.get("activityScore")).append(',')
                    .append(row.get("createdAt")).append('\n');
        }
        return csv.toString();
    }

    private Map<String, Object> activityRow(Long id, String name, List<Resource> items) {
        long views = items.stream().mapToLong(r -> nvl(r.getViewCount())).sum();
        long downloads = items.stream().mapToLong(r -> nvl(r.getDownloadCount())).sum();
        long favorites = items.stream().mapToLong(r -> nvl(r.getFavoriteCount())).sum();
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        row.put("resourceCount", (long) items.size());
        row.put("viewTotal", views);
        row.put("downloadTotal", downloads);
        row.put("favoriteTotal", favorites);
        row.put("activityScore", views + downloads * 3 + favorites * 2);
        return row;
    }

    private Map<String, Object> toActivityRow(Resource resource) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", resource.getId());
        row.put("title", resource.getTitle());
        row.put("type", resource.getType());
        row.put("category", resource.getCategory());
        row.put("viewCount", nvl(resource.getViewCount()));
        row.put("downloadCount", nvl(resource.getDownloadCount()));
        row.put("favoriteCount", nvl(resource.getFavoriteCount()));
        row.put("activityScore", nvl(resource.getViewCount()) + nvl(resource.getDownloadCount()) * 3
                + nvl(resource.getFavoriteCount()) * 2);
        row.put("createdAt", resource.getCreatedAt());
        return row;
    }

    private Long countType(String type) {
        return resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery().eq(Resource::getType, type));
    }

    private Long countStatus(String status) {
        return resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery().eq(Resource::getAuditStatus, status));
    }

    private long sum(String column) {
        List<Object> values = resourceMapper.selectObjs(new QueryWrapper<Resource>().select("COALESCE(SUM(" + column + "),0)"));
        if (values.isEmpty() || values.get(0) == null) {
            return 0;
        }
        return ((Number) values.get(0)).longValue();
    }

    private int clamp(int limit) {
        return Math.min(50, Math.max(1, limit));
    }

    private long nvl(Integer value) {
        return value == null ? 0 : value;
    }

    private String escape(String value) {
        if (value == null) {
            return "";
        }
        String escaped = value.replace("\"", "\"\"");
        return escaped.contains(",") || escaped.contains("\"") || escaped.contains("\n")
                ? "\"" + escaped + "\"" : escaped;
    }
}
