package com.college.reshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

/**
 * 教学资源与竞赛资料统一实体。
 * type = TEACHING 时使用 courseId；type = COMPETITION 时使用 competitionCategoryId。
 */
@Data
@TableName("resource_item")
public class Resource {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String type;

    private String category;

    private String title;

    private String description;

    private Long courseId;

    private Long chapterId;

    private Long competitionCategoryId;

    private Long uploaderId;

    private String version;

    private String tags;

    private String fileName;

    private String filePath;

    private Long fileSize;

    private String externalUrl;

    private String auditStatus;

    private String auditRemark;

    private String shelfStatus;

    private Integer viewCount;

    private Integer downloadCount;

    private Integer favoriteCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
