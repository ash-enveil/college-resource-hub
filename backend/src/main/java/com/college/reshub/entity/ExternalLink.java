package com.college.reshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("external_link")
public class ExternalLink {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String title;

    private String url;

    private String tags;

    private String description;

    private Long submitterId;

    private String status;

    private String auditRemark;

    private Integer favoriteCount;

    private LocalDateTime createdAt;

    private LocalDateTime updatedAt;
}
