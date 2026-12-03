package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.college.reshub.common.BizException;
import com.college.reshub.common.Enums;
import com.college.reshub.common.Statuses;
import com.college.reshub.common.TextUtils;
import com.college.reshub.dto.UserForms;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.entity.Favorite;
import com.college.reshub.entity.LinkFavorite;
import com.college.reshub.entity.Resource;
import com.college.reshub.entity.SysUser;
import com.college.reshub.entity.UserBehavior;
import com.college.reshub.mapper.ExternalLinkMapper;
import com.college.reshub.mapper.FavoriteMapper;
import com.college.reshub.mapper.LinkFavoriteMapper;
import com.college.reshub.mapper.ResourceMapper;
import com.college.reshub.mapper.SysUserMapper;
import com.college.reshub.mapper.UserBehaviorMapper;
import com.college.reshub.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * 用户管理 + 个人中心。
 * 密码只以 BCrypt 哈希落库，实体序列化时通过 @JsonIgnore 屏蔽 passwordHash。
 */
@Service
@RequiredArgsConstructor
public class UserService {

    private static final int MAX_PAGE_SIZE = 100;
    private static final int MAX_HISTORY_LIMIT = 100;

    private final SysUserMapper userMapper;
    private final FavoriteMapper favoriteMapper;
    private final LinkFavoriteMapper linkFavoriteMapper;
    private final ResourceMapper resourceMapper;
    private final ExternalLinkMapper linkMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final PasswordEncoder passwordEncoder;

    // ---------- 管理员 ----------

    public Page<SysUser> page(String keyword, String role, long pageNo, long pageSize) {
        Page<SysUser> page = new Page<>(Math.max(1, pageNo), Math.min(MAX_PAGE_SIZE, Math.max(1, pageSize)));
        return userMapper.selectPage(page, Wrappers.<SysUser>lambdaQuery()
                .eq(StringUtils.hasText(role), SysUser::getRole, TextUtils.upper(role))
                .and(StringUtils.hasText(keyword), q -> q
                        .like(SysUser::getUsername, keyword)
                        .or().like(SysUser::getRealName, keyword))
                .orderByAsc(SysUser::getId));
    }

    public SysUser create(UserForms.CreateForm form) {
        long exists = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                .eq(SysUser::getUsername, form.username().trim()));
        if (exists > 0) {
            throw new BizException("用户名已存在");
        }
        SysUser user = new SysUser();
        user.setUsername(form.username().trim());
        user.setPasswordHash(passwordEncoder.encode(form.password()));
        user.setRealName(form.realName().trim());
        user.setRole(parseRole(form.role()).name());
        user.setSpecialtyId(form.specialtyId());
        user.setStatus(StringUtils.hasText(form.status()) ? TextUtils.upper(form.status()) : Statuses.ACTIVE);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }

    public SysUser update(Long id, UserForms.UpdateForm form, LoginUser operator) {
        SysUser user = require(id);
        if (user.getId().equals(operator.id()) && isAdmin(user) && !isAdmin(parseRole(form.role()).name())) {
            throw new BizException("不能取消自己的管理员角色");
        }
        user.setRealName(form.realName().trim());
        user.setRole(parseRole(form.role()).name());
        user.setSpecialtyId(form.specialtyId());
        user.setStatus(normalizeStatus(form.status()));
        userMapper.updateById(user);
        return user;
    }

    public void resetPassword(Long id, String newPassword) {
        SysUser user = require(id);
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }

    @Transactional
    public void delete(Long id, LoginUser operator) {
        if (id.equals(operator.id())) {
            throw new BizException("不能删除当前登录账号");
        }
        SysUser user = require(id);
        if (isAdmin(user)) {
            Long adminCount = userMapper.selectCount(Wrappers.<SysUser>lambdaQuery()
                    .eq(SysUser::getRole, Enums.Role.ADMIN.name())
                    .eq(SysUser::getStatus, Statuses.ACTIVE));
            if (adminCount <= 1) {
                throw new BizException("系统至少需要保留一个启用状态的管理员");
            }
        }
        Long uploads = resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getUploaderId, id));
        if (uploads > 0) {
            throw new BizException("该用户仍有 " + uploads + " 份资源，请先转移资源或将账号置为禁用");
        }
        favoriteMapper.delete(Wrappers.<Favorite>lambdaQuery().eq(Favorite::getUserId, id));
        linkFavoriteMapper.delete(Wrappers.<LinkFavorite>lambdaQuery().eq(LinkFavorite::getUserId, id));
        behaviorMapper.delete(Wrappers.<UserBehavior>lambdaQuery().eq(UserBehavior::getUserId, id));
        userMapper.deleteById(id);
    }

    // ---------- 个人中心 ----------

    public Map<String, Object> summary(LoginUser user) {
        Long userId = user.id();
        Map<String, Object> data = new LinkedHashMap<>();
        data.put("user", require(userId));
        data.put("favoriteCount", favoriteMapper.selectCount(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, userId)));
        data.put("linkFavoriteCount", linkFavoriteMapper.selectCount(Wrappers.<LinkFavorite>lambdaQuery()
                .eq(LinkFavorite::getUserId, userId)));
        data.put("uploadCount", resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getUploaderId, userId)));
        data.put("behaviorCount", behaviorMapper.selectCount(Wrappers.<UserBehavior>lambdaQuery()
                .eq(UserBehavior::getUserId, userId)));
        return data;
    }

    public void updateProfile(Long userId, String realName) {
        SysUser user = require(userId);
        user.setRealName(realName.trim());
        userMapper.updateById(user);
    }

    public void changePassword(Long userId, String oldPassword, String newPassword) {
        SysUser user = require(userId);
        if (!passwordEncoder.matches(oldPassword, user.getPasswordHash())) {
            throw new BizException("原密码不正确");
        }
        if (oldPassword.equals(newPassword)) {
            throw new BizException("新密码不能与原密码相同");
        }
        user.setPasswordHash(passwordEncoder.encode(newPassword));
        userMapper.updateById(user);
    }

    public List<Map<String, Object>> favoriteResources(Long userId) {
        List<Favorite> favorites = favoriteMapper.selectList(Wrappers.<Favorite>lambdaQuery()
                .eq(Favorite::getUserId, userId)
                .orderByDesc(Favorite::getCreatedAt));
        if (favorites.isEmpty()) {
            return List.of();
        }
        Map<Long, Resource> resources = resourcesById(
                favorites.stream().map(Favorite::getResourceId).toList());
        List<Map<String, Object>> rows = new ArrayList<>(favorites.size());
        for (Favorite favorite : favorites) {
            Resource resource = resources.get(favorite.getResourceId());
            if (resource == null) {
                continue;
            }
            rows.add(pair("resource", resource, favorite.getCreatedAt()));
        }
        return rows;
    }

    public List<Map<String, Object>> favoriteLinks(Long userId) {
        List<LinkFavorite> favorites = linkFavoriteMapper.selectList(Wrappers.<LinkFavorite>lambdaQuery()
                .eq(LinkFavorite::getUserId, userId)
                .orderByDesc(LinkFavorite::getCreatedAt));
        if (favorites.isEmpty()) {
            return List.of();
        }
        Map<Long, ExternalLink> links = linksById(favorites.stream().map(LinkFavorite::getLinkId).toList());
        List<Map<String, Object>> rows = new ArrayList<>(favorites.size());
        for (LinkFavorite favorite : favorites) {
            ExternalLink link = links.get(favorite.getLinkId());
            if (link == null) {
                continue;
            }
            rows.add(pair("link", link, favorite.getCreatedAt()));
        }
        return rows;
    }

    public List<Resource> uploads(Long userId) {
        return resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getUploaderId, userId)
                .orderByDesc(Resource::getCreatedAt));
    }

    public List<Map<String, Object>> history(Long userId, int limit) {
        int size = Math.min(MAX_HISTORY_LIMIT, Math.max(1, limit));
        List<UserBehavior> behaviors = behaviorMapper.selectList(Wrappers.<UserBehavior>lambdaQuery()
                .eq(UserBehavior::getUserId, userId)
                .orderByDesc(UserBehavior::getCreatedAt)
                .last("LIMIT " + size));
        if (behaviors.isEmpty()) {
            return List.of();
        }
        Map<Long, Resource> resources = resourcesById(behaviors.stream()
                .map(UserBehavior::getResourceId)
                .filter(Objects::nonNull)
                .distinct()
                .toList());
        List<Map<String, Object>> rows = new ArrayList<>(behaviors.size());
        for (UserBehavior behavior : behaviors) {
            Resource resource = resources.get(behavior.getResourceId());
            if (resource == null) {
                continue;
            }
            Map<String, Object> row = new LinkedHashMap<>();
            row.put("behaviorType", behavior.getBehaviorType());
            row.put("createdAt", behavior.getCreatedAt());
            row.put("resource", resource);
            rows.add(row);
        }
        return rows;
    }

    public SysUser require(Long id) {
        SysUser user = userMapper.selectById(id);
        if (user == null) {
            throw BizException.notFound("用户不存在");
        }
        return user;
    }

    // ---------- 内部方法 ----------

    /** 一次批量取资源并按 id 建索引，避免逐条查询 */
    private Map<Long, Resource> resourcesById(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return resourceMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(Resource::getId, resource -> resource, (first, second) -> first));
    }

    private Map<Long, ExternalLink> linksById(Collection<Long> ids) {
        if (ids == null || ids.isEmpty()) {
            return Map.of();
        }
        return linkMapper.selectBatchIds(ids).stream()
                .collect(Collectors.toMap(ExternalLink::getId, link -> link, (first, second) -> first));
    }

    /** 收藏列表行：{ 关联对象, 收藏时间 } */
    private Map<String, Object> pair(String key, Object value, Object favoritedAt) {
        Map<String, Object> row = new LinkedHashMap<>();
        row.put(key, value);
        row.put("favoritedAt", favoritedAt);
        return row;
    }

    private Enums.Role parseRole(String role) {
        Enums.Role parsed = Enums.parse(Enums.Role.class, role, null);
        if (parsed == null) {
            throw new BizException("角色必须是 ADMIN / TEACHER / STUDENT");
        }
        return parsed;
    }

    private String normalizeStatus(String status) {
        String value = StringUtils.hasText(status) ? TextUtils.upper(status) : Statuses.ACTIVE;
        if (!Statuses.ACTIVE.equals(value) && !Statuses.DISABLED.equals(value)) {
            throw new BizException("状态必须是 ACTIVE 或 DISABLED");
        }
        return value;
    }

    private boolean isAdmin(SysUser user) {
        return isAdmin(user.getRole());
    }

    private boolean isAdmin(String role) {
        return Enums.Role.ADMIN.name().equals(role);
    }
}
