package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.baomidou.mybatisplus.extension.plugins.pagination.Page;
import com.college.reshub.common.BizException;
import com.college.reshub.common.Enums;
import com.college.reshub.common.Statuses;
import com.college.reshub.common.TextUtils;
import com.college.reshub.dto.LinkForm;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.entity.LinkFavorite;
import com.college.reshub.mapper.ExternalLinkMapper;
import com.college.reshub.mapper.LinkFavoriteMapper;
import com.college.reshub.security.LoginUser;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.net.URI;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Objects;

/**
 * 外部学习链接：只保存标题、标签和 URL，不抓取第三方内容。
 * 学生提交进入待审核，教师/管理员提交直接通过，管理员可统一复审。
 */
@Service
@RequiredArgsConstructor
public class LinkService {

    private static final int MAX_PAGE_SIZE = 100;

    private final ExternalLinkMapper linkMapper;
    private final LinkFavoriteMapper linkFavoriteMapper;

    public List<ExternalLink> listApproved(String keyword) {
        return linkMapper.selectList(Wrappers.<ExternalLink>lambdaQuery()
                .eq(ExternalLink::getStatus, Statuses.APPROVED)
                .and(StringUtils.hasText(keyword), q -> q
                        .like(ExternalLink::getTitle, keyword)
                        .or().like(ExternalLink::getTags, keyword))
                .orderByDesc(ExternalLink::getFavoriteCount)
                .orderByDesc(ExternalLink::getCreatedAt));
    }

    public Page<ExternalLink> page(String keyword, String status, long pageNo, long pageSize) {
        Page<ExternalLink> page = new Page<>(Math.max(1, pageNo), Math.min(MAX_PAGE_SIZE, Math.max(1, pageSize)));
        return linkMapper.selectPage(page, Wrappers.<ExternalLink>lambdaQuery()
                .eq(StringUtils.hasText(status), ExternalLink::getStatus, TextUtils.upper(status))
                .and(StringUtils.hasText(keyword), q -> q
                        .like(ExternalLink::getTitle, keyword)
                        .or().like(ExternalLink::getTags, keyword)
                        .or().like(ExternalLink::getUrl, keyword))
                .orderByDesc(ExternalLink::getCreatedAt));
    }

    public List<ExternalLink> mine(Long userId) {
        return linkMapper.selectList(Wrappers.<ExternalLink>lambdaQuery()
                .eq(ExternalLink::getSubmitterId, userId)
                .orderByDesc(ExternalLink::getCreatedAt));
    }

    public ExternalLink create(LinkForm form, LoginUser submitter) {
        ExternalLink link = new ExternalLink();
        link.setTitle(form.title().trim());
        link.setUrl(normalizeUrl(form.url()));
        link.setTags(TextUtils.normalizeTags(form.tags()));
        link.setDescription(form.description());
        link.setSubmitterId(submitter.id());
        link.setStatus(isTrusted(submitter) ? Statuses.APPROVED : Statuses.PENDING);
        link.setFavoriteCount(0);
        link.setCreatedAt(LocalDateTime.now());
        link.setUpdatedAt(LocalDateTime.now());
        linkMapper.insert(link);
        return link;
    }

    @Transactional
    public boolean toggleFavorite(Long linkId, LoginUser user) {
        ExternalLink link = linkMapper.selectById(linkId);
        if (link == null || !Statuses.APPROVED.equals(link.getStatus())) {
            throw BizException.notFound("链接不存在或未通过审核");
        }
        LinkFavorite existing = linkFavoriteMapper.selectOne(Wrappers.<LinkFavorite>lambdaQuery()
                .eq(LinkFavorite::getUserId, user.id())
                .eq(LinkFavorite::getLinkId, linkId));
        if (existing == null) {
            linkFavoriteMapper.insert(buildFavorite(linkId, user.id()));
            linkMapper.update(null, Wrappers.<ExternalLink>lambdaUpdate()
                    .eq(ExternalLink::getId, linkId)
                    .setSql("favorite_count = favorite_count + 1"));
            return true;
        }
        linkFavoriteMapper.deleteById(existing.getId());
        linkMapper.update(null, Wrappers.<ExternalLink>lambdaUpdate()
                .eq(ExternalLink::getId, linkId)
                .setSql("favorite_count = CASE WHEN favorite_count > 0 THEN favorite_count - 1 ELSE 0 END"));
        return false;
    }

    public ExternalLink audit(Long id, boolean approve, String remark) {
        ExternalLink link = require(id);
        link.setStatus(approve ? Statuses.APPROVED : Statuses.REJECTED);
        link.setAuditRemark(remark);
        link.setUpdatedAt(LocalDateTime.now());
        linkMapper.updateById(link);
        return link;
    }

    @Transactional
    public void delete(Long id, LoginUser operator) {
        ExternalLink link = require(id);
        if (!isAdmin(operator) && !Objects.equals(link.getSubmitterId(), operator.id())) {
            throw BizException.forbidden("只能删除自己提交的链接");
        }
        linkFavoriteMapper.delete(Wrappers.<LinkFavorite>lambdaQuery().eq(LinkFavorite::getLinkId, id));
        linkMapper.deleteById(id);
    }

    public boolean isFavorite(Long linkId, Long userId) {
        if (userId == null) {
            return false;
        }
        return linkFavoriteMapper.selectCount(Wrappers.<LinkFavorite>lambdaQuery()
                .eq(LinkFavorite::getUserId, userId)
                .eq(LinkFavorite::getLinkId, linkId)) > 0;
    }

    private ExternalLink require(Long id) {
        ExternalLink link = linkMapper.selectById(id);
        if (link == null) {
            throw BizException.notFound("链接不存在");
        }
        return link;
    }

    private LinkFavorite buildFavorite(Long linkId, Long userId) {
        LinkFavorite favorite = new LinkFavorite();
        favorite.setUserId(userId);
        favorite.setLinkId(linkId);
        favorite.setCreatedAt(LocalDateTime.now());
        return favorite;
    }

    /** 教师与管理员提交的外链直接通过，学生提交需要审核 */
    private boolean isTrusted(LoginUser submitter) {
        return Enums.Role.ADMIN.name().equals(submitter.role())
                || Enums.Role.TEACHER.name().equals(submitter.role());
    }

    private boolean isAdmin(LoginUser operator) {
        return Enums.Role.ADMIN.name().equals(operator.role());
    }

    /**
     * 只接受 http/https 且带 host 的地址；非法输入统一转为业务异常。
     */
    private String normalizeUrl(String raw) {
        String url = raw.trim();
        try {
            URI uri = URI.create(url);
            if (!"http".equalsIgnoreCase(uri.getScheme()) && !"https".equalsIgnoreCase(uri.getScheme())) {
                throw new BizException("只支持 http/https 链接");
            }
            if (!StringUtils.hasText(uri.getHost())) {
                throw new BizException("链接地址格式不正确");
            }
        } catch (IllegalArgumentException e) {
            throw new BizException("链接地址格式不正确");
        }
        return url;
    }
}
