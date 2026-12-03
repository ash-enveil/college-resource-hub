package com.college.reshub.mapper;

import com.baomidou.mybatisplus.core.metadata.IPage;
import com.college.reshub.entity.Resource;
import org.apache.ibatis.annotations.Param;

/**
 * 资源多条件检索走 XML 动态 SQL，对应实训课上的 <where> + <if> + #{} 写法，
 * 也方便答辩时讲清“为什么复杂查询不用全拼 Wrapper”。
 */
public interface ResourceSearchMapper {

    IPage<Resource> search(IPage<Resource> page,
                           @Param("type") String type,
                           @Param("category") String category,
                           @Param("courseId") Long courseId,
                           @Param("chapterId") Long chapterId,
                           @Param("competitionCategoryId") Long competitionCategoryId,
                           @Param("keyword") String keyword,
                           @Param("auditStatus") String auditStatus,
                           @Param("shelfStatus") String shelfStatus,
                           @Param("uploaderId") Long uploaderId);
}
