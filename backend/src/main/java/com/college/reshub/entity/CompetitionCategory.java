package com.college.reshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("competition_category")
public class CompetitionCategory {

    @TableId(type = IdType.AUTO)
    private Long id;

    private String name;

    private String level;

    private Long courseDirectionId;

    private String description;

    private Long createdBy;

    private LocalDateTime createdAt;
}
