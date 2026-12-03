package com.college.reshub.entity;

import com.baomidou.mybatisplus.annotation.IdType;
import com.baomidou.mybatisplus.annotation.TableId;
import com.baomidou.mybatisplus.annotation.TableName;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@TableName("course_offering")
public class CourseOffering {

    @TableId(type = IdType.AUTO)
    private Long id;

    private Long courseId;

    private String semester;

    private String className;

    private Long teacherId;

    private String status;

    private LocalDateTime createdAt;
}
