package com.college.reshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("resource_audit")
public class ResourceAudit {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long resourceId;

    private Long auditorId;

    private String action;

    private String remark;

    private LocalDateTime createdAt;
}
