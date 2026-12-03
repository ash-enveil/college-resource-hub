package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.college.reshub.common.BizException;
import com.college.reshub.common.Enums;
import com.college.reshub.dto.ResourceUpdateForm;
import com.college.reshub.entity.Chapter;
import com.college.reshub.entity.Favorite;
import com.college.reshub.entity.Resource;
import com.college.reshub.entity.ResourceAudit;
import com.college.reshub.entity.UserBehavior;
import com.college.reshub.mapper.ChapterMapper;
import com.college.reshub.mapper.CompetitionCategoryMapper;
import com.college.reshub.mapper.CourseMapper;
import com.college.reshub.mapper.FavoriteMapper;
import com.college.reshub.mapper.ResourceAuditMapper;
import com.college.reshub.mapper.ResourceMapper;
import com.college.reshub.mapper.ResourceSearchMapper;
import com.college.reshub.mapper.UserBehaviorMapper;
import com.college.reshub.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;
import org.springframework.web.multipart.MultipartFile;

import java.nio.file.Path;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Locale;

@Service
@RequiredArgsConstructor
public class ResourceService {

    private static final String APPROVED = "APPROVED";
    private static final String REJECTED = "REJECTED";
    private static final String PENDING = "PENDING";
    private static final String ON = "ON";
    private static final String OFF = "OFF";

    private final ResourceMapper resourceMapper;
    private final ResourceSearchMapper resourceSearchMapper;
    private final ResourceAuditMapper auditMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final FavoriteMapper favoriteMapper;
    private final ChapterMapper chapterMapper;
    private final CourseMapper courseMapper;
    private final CompetitionCategoryMapper competitionMapper;
    private final StorageService storageService;
    private final RecommendCache recommendCache;

    // ---------- 查询 ----------

    public Page<Resource> search(ResourceQuery query, boolean onlyVisible) {
        long pageNo = Math.max(1, query.page());
        long pageSize = Math.min(100, Math.max(1, query.size()));
        Page<Resource> page = new Page<>(pageNo, pageSize);

        String auditStatus = onlyVisible ? APPROVED : upper(query.auditStatus());
        String shelfStatus = onlyVisible ? ON : upper(query.shelfStatus());
        Long uploaderId = onlyVisible ? null : query.uploaderId();

        return (Page<Resource>) resourceSearchMapper.search(page,
                upper(query.type()), upper(query.category()),
                query.courseId(), query.chapterId(), query.competitionCategoryId(), query.keyword(),
                auditStatus, shelfStatus, uploaderId);
    }

    public Resource require(Long id) {
        Resource resource = resourceMapper.selectById(id);
        if (resource == null) {
            throw BizException.notFound("资源不存在");
        }
        return resource;
    }

    public Resource detailFor(Resource resource, LoginUser user) {
        boolean visible = APPROVED.equals(resource.getAuditStatus()) && ON.equals(resource.getShelfStatus());
        boolean owner = user != null && (isAdmin(user) || user.id().equals(resource.getUploaderId()));
        if (!visible && !owner) {
            throw BizException.notFound("资源不存在或未上架");
        }
        return resource;
    }

    // ---------- 上传 ----------

    @Transactional
    public Resource create(MultipartFile file, ResourceForm form, LoginUser operator) {
        Enums.ResourceType type = Enums.parse(Enums.ResourceType.class, form.type(), null);
        if (type == null) {
            throw new BizException("资源类型必须是 TEACHING 或 COMPETITION");
        }
        Enums.Category category = Enums.parse(Enums.Category.class, form.category(), null);
        if (category == null) {
            throw new BizException("资源类别不能为空");
        }
        if (!StringUtils.hasText(form.title())) {
            throw new BizException("资源标题不能为空");
        }
        validateAssociation(type, form.courseId(), form.chapterId(), form.competitionCategoryId());
        boolean hasFile = file != null && !file.isEmpty();
        if (!hasFile && !StringUtils.hasText(form.externalUrl())) {
            throw new BizException("请上传文件或填写外部链接");
        }

        Resource resource = new Resource();
        resource.setType(type.name());
        resource.setCategory(category.name());
        resource.setTitle(form.title().trim());
        resource.setDescription(form.description());
        resource.setCourseId(form.courseId());
        resource.setChapterId(form.chapterId());
        resource.setCompetitionCategoryId(form.competitionCategoryId());
        resource.setUploaderId(operator.id());
        resource.setVersion(form.version());
        resource.setTags(normalizeTags(form.tags()));
        resource.setExternalUrl(form.externalUrl());

        if (hasFile) {
            StorageService.StoredFile stored = storageService.store(file, type.name());
            resource.setFileName(stored.originalName());
            resource.setFilePath(stored.relativePath());
            resource.setFileSize(stored.size());
        }

        resource.setAuditStatus(PENDING);
        resource.setShelfStatus(OFF);
        resource.setViewCount(0);
        resource.setDownloadCount(0);
        resource.setFavoriteCount(0);
        resource.setCreatedAt(LocalDateTime.now());
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.insert(resource);
        return resource;
    }

    @Transactional
    public List<Resource> batchCreate(List<MultipartFile> files, ResourceForm form, LoginUser operator) {
        if (files == null || files.isEmpty()) {
            throw new BizException("请选择要上传的文件");
        }
        return files.stream().map(file -> {
            ResourceForm single = new ResourceForm(form.type(), form.category(),
                    files.size() == 1 && StringUtils.hasText(form.title())
                            ? form.title()
                            : baseName(file.getOriginalFilename()),
                    form.description(), form.courseId(), form.chapterId(),
                    form.competitionCategoryId(), form.version(), form.tags(), null);
            return create(file, single, operator);
        }).toList();
    }

    // ---------- 维护 ----------

    @Transactional
    public Resource update(Long id, ResourceUpdateForm form, LoginUser operator) {
        Resource resource = require(id);
        if (!isAdmin(operator) && !operator.id().equals(resource.getUploaderId())) {
            throw BizException.forbidden("只能修改自己上传的资源");
        }
        Enums.ResourceType type = Enums.parse(Enums.ResourceType.class, resource.getType(), null);
        validateAssociation(type, form.courseId(), form.chapterId(), form.competitionCategoryId());

        resource.setTitle(form.title().trim());
        resource.setDescription(form.description());
        if (StringUtils.hasText(form.category())) {
            resource.setCategory(Enums.parse(Enums.Category.class, form.category(), null).name());
        }
        resource.setCourseId(form.courseId());
        resource.setChapterId(form.chapterId());
        resource.setCompetitionCategoryId(form.competitionCategoryId());
        resource.setVersion(form.version());
        resource.setTags(normalizeTags(form.tags()));
        resource.setExternalUrl(form.externalUrl());
        // 已上架资源修改内容后重新进入审核，避免绕过审核更新
        if (APPROVED.equals(resource.getAuditStatus())) {
            resource.setAuditStatus(PENDING);
            resource.setShelfStatus(OFF);
        }
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.updateById(resource);
        return resource;
    }

    @Transactional
    public void delete(Long id, LoginUser operator) {
        Resource resource = require(id);
        if (!isAdmin(operator) && !operator.id().equals(resource.getUploaderId())) {
            throw BizException.forbidden("只能删除自己上传的资源");
        }
        favoriteMapper.delete(Wrappers.<Favorite>lambdaQuery().eq(Favorite::getResourceId, id));
        behaviorMapper.delete(Wrappers.<UserBehavior>lambdaQuery().eq(UserBehavior::getResourceId, id));
        auditMapper.delete(Wrappers.<ResourceAudit>lambdaQuery().eq(ResourceAudit::getResourceId, id));
        if (StringUtils.hasText(resource.getFilePath())) {
            storageService.delete(resource.getFilePath());
        }
        resourceMapper.deleteById(id);
    }

    // ---------- 审核与上下架 ----------

    @Transactional
    public Resource audit(Long id, String action, String remark, LoginUser auditor) {
        Resource resource = require(id);
        Enums.AuditAction auditAction = Enums.parse(Enums.AuditAction.class, action, null);
        if (auditAction == null) {
            throw new BizException("审核动作必须是 APPROVE 或 REJECT");
        }
        if (auditAction == Enums.AuditAction.APPROVE) {
            resource.setAuditStatus(APPROVED);
        } else {
            resource.setAuditStatus(REJECTED);
            resource.setShelfStatus(OFF);
        }
        resource.setAuditRemark(remark);
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.updateById(resource);

        ResourceAudit log = new ResourceAudit();
        log.setResourceId(id);
        log.setAuditorId(auditor.id());
        log.setAction(auditAction.name());
        log.setRemark(remark);
        log.setCreatedAt(LocalDateTime.now());
        auditMapper.insert(log);
        return resource;
    }

    public Resource shelf(Long id, boolean on) {
        Resource resource = require(id);
        if (on && !APPROVED.equals(resource.getAuditStatus())) {
            throw new BizException("未通过审核的资源不能上架");
        }
        resource.setShelfStatus(on ? ON : OFF);
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.updateById(resource);
        return resource;
    }

    // ---------- 访问、下载、收藏 ----------

    public Resource view(Long id, LoginUser user) {
        Resource resource = detailFor(require(id), user);
        resourceMapper.update(null, Wrappers.<Resource>lambdaUpdate()
                .eq(Resource::getId, id)
                .setSql("view_count = view_count + 1"));
        recordBehavior(user == null ? null : user.id(), id, Enums.BehaviorType.VIEW);
        resource.setViewCount(resource.getViewCount() + 1);
        return resource;
    }

    public Resource prepareDownload(Long id, LoginUser user) {
        Resource resource = detailFor(require(id), user);
        if (!StringUtils.hasText(resource.getFilePath())) {
            throw new BizException("该资源没有可下载文件，请访问外部链接");
        }
        // 先确认文件真实存在，再累加下载量，避免“计数成功但下载失败”
        storageService.resolve(resource.getFilePath());
        resourceMapper.update(null, Wrappers.<Resource>lambdaUpdate()
                .eq(Resource::getId, id)
                .setSql("download_count = download_count + 1"));
        recordBehavior(user == null ? null : user.id(), id, Enums.BehaviorType.DOWNLOAD);
        return resource;
    }

    @Transactional
    public boolean toggleFavorite(Long id, LoginUser user) {
        detailFor(require(id), user);
        Favorite existing = favoriteMapper.selectOne(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, user.id())
                .eq(Favorite::getResourceId, id));
        if (existing == null) {
            Favorite favorite = new Favorite();
            favorite.setUserId(user.id());
            favorite.setResourceId(id);
            favorite.setCreatedAt(LocalDateTime.now());
            favoriteMapper.insert(favorite);
            changeFavoriteCount(id, 1);
            recordBehavior(user.id(), id, Enums.BehaviorType.FAVORITE);
            return true;
        }
        favoriteMapper.deleteById(existing.getId());
        changeFavoriteCount(id, -1);
        recommendCache.evictUser(user.id());
        return false;
    }

    public boolean isFavorite(Long id, Long userId) {
        if (userId == null) {
            return false;
        }
        return favoriteMapper.selectCount(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .eq(Favorite::getResourceId, id)) > 0;
    }

    public List<Resource> hot(int limit) {
        return resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getAuditStatus, APPROVED)
                .eq(Resource::getShelfStatus, ON)
                .orderByDesc(Resource::getViewCount)
                .orderByDesc(Resource::getDownloadCount)
                .orderByDesc(Resource::getFavoriteCount)
                .last("LIMIT " + Math.max(1, limit)));
    }

    public long countBehaviors(Long userId) {
        return behaviorMapper.selectCount(Wrappers.<UserBehavior>lambdaQuery().eq(UserBehavior::getUserId, userId));
    }

    public Path resolveFile(Resource resource) {
        return storageService.resolve(resource.getFilePath());
    }

    // ---------- 内部方法 ----------

    private void validateAssociation(Enums.ResourceType type, Long courseId, Long chapterId, Long competitionId) {
        if (type == Enums.ResourceType.TEACHING) {
            if (courseId == null) {
                throw new BizException("教学资源必须关联课程");
            }
            if (courseMapper.selectById(courseId) == null) {
                throw new BizException("关联课程不存在");
            }
            if (chapterId != null) {
                Chapter chapter = chapterMapper.selectById(chapterId);
                if (chapter == null || !courseId.equals(chapter.getCourseId())) {
                    throw new BizException("章节与课程不匹配");
                }
            }
        } else if (competitionId == null) {
            throw new BizException("竞赛资料必须关联竞赛分类");
        } else if (competitionMapper.selectById(competitionId) == null) {
            throw new BizException("关联竞赛分类不存在");
        }
    }

    private void changeFavoriteCount(Long id, int delta) {
        resourceMapper.update(null, Wrappers.<Resource>lambdaUpdate()
                .eq(Resource::getId, id)
                .setSql("favorite_count = CASE WHEN favorite_count + (" + delta + ") < 0 THEN 0 ELSE favorite_count + (" + delta + ") END")
                .set(Resource::getUpdatedAt, LocalDateTime.now()));
    }

    private void recordBehavior(Long userId, Long resourceId, Enums.BehaviorType type) {
        if (userId == null) {
            return;
        }
        UserBehavior behavior = new UserBehavior();
        behavior.setUserId(userId);
        behavior.setResourceId(resourceId);
        behavior.setBehaviorType(type.name());
        behavior.setCreatedAt(LocalDateTime.now());
        behaviorMapper.insert(behavior);
        recommendCache.evictUser(userId);
    }

    private boolean isAdmin(LoginUser user) {
        return Enums.Role.ADMIN.name().equals(user.role());
    }

    private String normalizeTags(String tags) {
        if (!StringUtils.hasText(tags)) {
            return "";
        }
        return String.join(",", tags.split("[,，;；、]+"));
    }

    private String baseName(String filename) {
        if (!StringUtils.hasText(filename)) {
            return "未命名资源";
        }
        int dot = filename.lastIndexOf('.');
        return dot > 0 ? filename.substring(0, dot) : filename;
    }

    private String upper(String value) {
        return value == null ? null : value.trim().toUpperCase(Locale.ROOT);
    }
}
