package com.college.reshub.service;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.common.Statuses;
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
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * 统计分析：概览计数、上传/行为趋势、课程与竞赛维度活跃度、低活跃清单导出。
 * 聚合类指标下推到 SQL 一次算完，避免逐项 count 造成多次往返。
 */
@Service
@RequiredArgsConstructor
public class StatsService {

    /** 活跃度权重：下载 > 收藏 > 浏览，仅用于排序与展示 */
    private static final int DOWNLOAD_WEIGHT = 3;
    private static final int FAVORITE_WEIGHT = 2;

    private static final String CSV_HEADER = "资源ID,标题,类型,类别,浏览,下载,收藏,活跃度,创建时间\n";

    private final ResourceMapper resourceMapper;
    private final CourseMapper courseMapper;
    private final CompetitionCategoryMapper competitionMapper;
    private final ExternalLinkMapper linkMapper;
    private final SysUserMapper userMapper;
    private final UserBehaviorMapper behaviorMapper;

    public Map<String, Object> overview() {
        Map<String, Object> resourceTotals = resourceTotals();
        Map<String, Object> linkTotals = linkTotals();

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("resourceTotal", longValue(resourceTotals, "resource_total"));
        data.put("teachingTotal", longValue(resourceTotals, "teaching_total"));
        data.put("competitionTotal", longValue(resourceTotals, "competition_total"));
        data.put("pendingAudit", longValue(resourceTotals, "pending_total"));
        data.put("approvedTotal", longValue(resourceTotals, "approved_total"));
        data.put("onShelfTotal", longValue(resourceTotals, "on_shelf_total"));
        data.put("courseTotal", courseMapper.selectCount(null));
        data.put("competitionCategoryTotal", competitionMapper.selectCount(null));
        data.put("userTotal", userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getStatus, Statuses.ACTIVE)));
        data.put("externalLinkTotal", longValue(linkTotals, "link_total"));
        data.put("viewTotal", longValue(resourceTotals, "view_total"));
        data.put("downloadTotal", longValue(resourceTotals, "download_total"));
        data.put("favoriteTotal", longValue(resourceTotals, "favorite_total"));
        data.put("linkApproved", longValue(linkTotals, "link_approved"));
        data.put("linkPending", longValue(linkTotals, "link_pending"));
        return data;
    }

    public List<Map<String, Object>> dailyUploads(int days) {
        int span = clampSpan(days);
        LocalDate from = LocalDate.now().minusDays(span - 1L);
        List<Resource> resources = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .select(Resource::getId, Resource::getCreatedAt)
                .ge(Resource::getCreatedAt, from.atStartOfDay()));

        Map<LocalDate, Integer> counter = emptyCounter(span, from);
        for (Resource resource : resources) {
            LocalDateTime createdAt = resource.getCreatedAt();
            if (createdAt != null) {
                counter.computeIfPresent(createdAt.toLocalDate(), (date, count) -> count + 1);
            }
        }
        List<Map<String, Object>> trend = new ArrayList<>(span);
        counter.forEach((date, count) -> trend.add(trendItem(date, "count", count)));
        return trend;
    }

    /**
     * 行为趋势：按天统计浏览/下载/收藏，供答辩展示“资源使用情况”。
     */
    public List<Map<String, Object>> behaviorTrend(int days) {
        int span = clampSpan(days);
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
        List<Map<String, Object>> trend = new ArrayList<>(span);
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
        Map<Long, List<Resource>> grouped = groupBy(
                resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                        .eq(Resource::getType, Statuses.TYPE_TEACHING)
                        .select(Resource::getId, Resource::getCourseId, Resource::getViewCount,
                                Resource::getDownloadCount, Resource::getFavoriteCount)),
                Resource::getCourseId);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (Course course : courses) {
            List<Resource> items = grouped.get(course.getId());
            if (items != null && !items.isEmpty()) {
                rows.add(activityRow(course.getId(), course.getName(), items));
            }
        }
        rows.sort((a, b) -> Long.compare((Long) b.get("resourceCount"), (Long) a.get("resourceCount")));
        return rows.stream().limit(clamp(limit)).toList();
    }

    public List<Map<String, Object>> byCompetition(int limit) {
        List<CompetitionCategory> categories = competitionMapper.selectList(
                Wrappers.<CompetitionCategory>lambdaQuery().orderByAsc(CompetitionCategory::getId));
        Map<Long, List<Resource>> grouped = groupBy(
                resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                        .eq(Resource::getType, Statuses.TYPE_COMPETITION)
                        .select(Resource::getId, Resource::getCompetitionCategoryId, Resource::getViewCount,
                                Resource::getDownloadCount, Resource::getFavoriteCount)),
                Resource::getCompetitionCategoryId);

        List<Map<String, Object>> rows = new ArrayList<>();
        for (CompetitionCategory category : categories) {
            List<Resource> items = grouped.get(category.getId());
            if (items != null && !items.isEmpty()) {
                rows.add(activityRow(category.getId(), category.getName(), items));
            }
        }
        rows.sort((a, b) -> Long.compare((Long) b.get("resourceCount"), (Long) a.get("resourceCount")));
        return rows.stream().limit(clamp(limit)).toList();
    }

    public List<Map<String, Object>> topResources(int limit) {
        return activityRanked(limit, "DESC");
    }

    public List<Map<String, Object>> lowActivityResources(int limit) {
        return activityRanked(limit, "ASC");
    }

    /**
     * 低活跃清单导出：带 UTF-8 BOM，Excel 直接打开不乱码。
     */
    public String lowActivityCsv(int limit) {
        List<Map<String, Object>> rows = lowActivityResources(limit);
        StringBuilder csv = new StringBuilder(CSV_HEADER.length() + 1 + rows.size() * 64);
        csv.append('\uFEFF').append(CSV_HEADER);
        for (Map<String, Object> row : rows) {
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

    // ---------- 聚合查询 ----------

    /**
     * 资源维度的全部计数一次查出：原先 9 次 count/sum 合并为 1 次全表聚合。
     */
    private Map<String, Object> resourceTotals() {
        QueryWrapper<Resource> query = new QueryWrapper<Resource>()
                .select("COUNT(*) AS resource_total",
                        "COALESCE(SUM(CASE WHEN type = '" + Statuses.TYPE_TEACHING + "' THEN 1 ELSE 0 END), 0) AS teaching_total",
                        "COALESCE(SUM(CASE WHEN type = '" + Statuses.TYPE_COMPETITION + "' THEN 1 ELSE 0 END), 0) AS competition_total",
                        "COALESCE(SUM(CASE WHEN audit_status = '" + Statuses.PENDING + "' THEN 1 ELSE 0 END), 0) AS pending_total",
                        "COALESCE(SUM(CASE WHEN audit_status = '" + Statuses.APPROVED + "' THEN 1 ELSE 0 END), 0) AS approved_total",
                        "COALESCE(SUM(CASE WHEN shelf_status = '" + Statuses.SHELF_ON + "' THEN 1 ELSE 0 END), 0) AS on_shelf_total",
                        "COALESCE(SUM(view_count), 0) AS view_total",
                        "COALESCE(SUM(download_count), 0) AS download_total",
                        "COALESCE(SUM(favorite_count), 0) AS favorite_total");
        return firstRow(resourceMapper.selectMaps(query));
    }

    private Map<String, Object> linkTotals() {
        QueryWrapper<ExternalLink> query = new QueryWrapper<ExternalLink>()
                .select("COUNT(*) AS link_total",
                        "COALESCE(SUM(CASE WHEN status = '" + Statuses.APPROVED + "' THEN 1 ELSE 0 END), 0) AS link_approved",
                        "COALESCE(SUM(CASE WHEN status = '" + Statuses.PENDING + "' THEN 1 ELSE 0 END), 0) AS link_pending");
        return firstRow(linkMapper.selectMaps(query));
    }

    private List<Map<String, Object>> activityRanked(int limit, String direction) {
        QueryWrapper<Resource> query = new QueryWrapper<Resource>()
                .eq("audit_status", Statuses.APPROVED)
                .eq("shelf_status", Statuses.SHELF_ON)
                .last("ORDER BY (view_count + download_count * " + DOWNLOAD_WEIGHT
                        + " + favorite_count * " + FAVORITE_WEIGHT + ") " + direction
                        + " LIMIT " + clamp(limit));
        return resourceMapper.selectList(query).stream().map(this::toActivityRow).toList();
    }

    // ---------- 行构造 ----------

    private Map<String, Object> activityRow(Long id, String name, List<Resource> items) {
        long views = 0;
        long downloads = 0;
        long favorites = 0;
        for (Resource item : items) {
            views += nvl(item.getViewCount());
            downloads += nvl(item.getDownloadCount());
            favorites += nvl(item.getFavoriteCount());
        }
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", id);
        row.put("name", name);
        row.put("resourceCount", (long) items.size());
        row.put("viewTotal", views);
        row.put("downloadTotal", downloads);
        row.put("favoriteTotal", favorites);
        row.put("activityScore", views + downloads * DOWNLOAD_WEIGHT + favorites * FAVORITE_WEIGHT);
        return row;
    }

    private Map<String, Object> toActivityRow(Resource resource) {
        long views = nvl(resource.getViewCount());
        long downloads = nvl(resource.getDownloadCount());
        long favorites = nvl(resource.getFavoriteCount());
        Map<String, Object> row = new LinkedHashMap<>();
        row.put("id", resource.getId());
        row.put("title", resource.getTitle());
        row.put("type", resource.getType());
        row.put("category", resource.getCategory());
        row.put("viewCount", views);
        row.put("downloadCount", downloads);
        row.put("favoriteCount", favorites);
        row.put("activityScore", views + downloads * DOWNLOAD_WEIGHT + favorites * FAVORITE_WEIGHT);
        row.put("createdAt", resource.getCreatedAt());
        return row;
    }

    // ---------- 工具方法 ----------

    private <T> Map<Long, List<Resource>> groupBy(List<Resource> resources,
                                                  Function<Resource, Long> keyMapper) {
        return resources.stream()
                .filter(resource -> keyMapper.apply(resource) != null)
                .collect(Collectors.groupingBy(keyMapper));
    }

    private Map<LocalDate, Integer> emptyCounter(int span, LocalDate from) {
        Map<LocalDate, Integer> counter = new TreeMap<>();
        for (int i = 0; i < span; i++) {
            counter.put(from.plusDays(i), 0);
        }
        return counter;
    }

    private Map<String, Object> trendItem(LocalDate date, String key, Object value) {
        Map<String, Object> item = new LinkedHashMap<>();
        item.put("date", date.toString());
        item.put(key, value);
        return item;
    }

    private int clampSpan(int days) {
        return Math.min(90, Math.max(1, days));
    }

    private int clamp(int limit) {
        return Math.min(50, Math.max(1, limit));
    }

    private long nvl(Integer value) {
        return value == null ? 0 : value;
    }

    /** 汇总行转小写 key，兼容 H2 与 MySQL 对别名大小写的不同处理 */
    private Map<String, Object> firstRow(List<Map<String, Object>> rows) {
        if (rows == null || rows.isEmpty() || rows.get(0) == null) {
            return Map.of();
        }
        Map<String, Object> normalized = new HashMap<>();
        rows.get(0).forEach((key, value) -> normalized.put(key.toLowerCase(Locale.ROOT), value));
        return normalized;
    }

    private long longValue(Map<String, Object> row, String key) {
        Object value = row.get(key);
        return value instanceof Number number ? number.longValue() : 0L;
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
