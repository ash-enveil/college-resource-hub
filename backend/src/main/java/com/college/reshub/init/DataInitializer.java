package com.college.reshub.init;

import com.college.reshub.config.AppProperties;
import com.college.reshub.entity.Chapter;
import com.college.reshub.entity.CompetitionCategory;
import com.college.reshub.entity.Course;
import com.college.reshub.entity.CourseOffering;
import com.college.reshub.entity.ExternalLink;
import com.college.reshub.entity.Resource;
import com.college.reshub.entity.Specialty;
import com.college.reshub.entity.SysUser;
import com.college.reshub.entity.UserBehavior;
import com.college.reshub.mapper.ChapterMapper;
import com.college.reshub.mapper.CompetitionCategoryMapper;
import com.college.reshub.mapper.CourseMapper;
import com.college.reshub.mapper.CourseOfferingMapper;
import com.college.reshub.mapper.ExternalLinkMapper;
import com.college.reshub.mapper.ResourceMapper;
import com.college.reshub.mapper.SpecialtyMapper;
import com.college.reshub.mapper.SysUserMapper;
import com.college.reshub.mapper.UserBehaviorMapper;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;

/**
 * 首次启动写入演示数据，方便直接跑通登录、检索、审核、推荐与统计。
 * 通过 SEED_ENABLED=false 可关闭；账号密码来自 SEED_PASSWORD。
 */
@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final AppProperties properties;
    private final PasswordEncoder passwordEncoder;
    private final SysUserMapper userMapper;
    private final SpecialtyMapper specialtyMapper;
    private final CourseMapper courseMapper;
    private final CourseOfferingMapper offeringMapper;
    private final ChapterMapper chapterMapper;
    private final CompetitionCategoryMapper competitionMapper;
    private final ResourceMapper resourceMapper;
    private final UserBehaviorMapper behaviorMapper;
    private final ExternalLinkMapper linkMapper;

    @Override
    public void run(String... args) {
        if (!properties.getSeed().isEnabled() || userMapper.selectCount(null) > 0) {
            return;
        }
        String password = passwordEncoder.encode(properties.getSeed().getPassword());

        Specialty software = specialty("软件工程", "SE");
        Specialty computer = specialty("计算机科学与技术", "CS");
        specialty("网络空间安全", "CYBER");

        Course javaWeb = course(software.getId(), "SE301", "Java Web 开发", "Spring Boot + MyBatis 后端开发");
        Course database = course(software.getId(), "SE202", "数据库原理", "关系模型、SQL 与事务");
        Course machineLearning = course(computer.getId(), "CS401", "机器学习导论", "经典机器学习与深度学习入门");

        Chapter ch1 = chapter(javaWeb.getId(), 1, "Spring Boot 起步");
        Chapter ch2 = chapter(javaWeb.getId(), 2, "MyBatis 与数据访问");
        Chapter ch3 = chapter(javaWeb.getId(), 3, "拦截器与权限控制");
        Chapter ch4 = chapter(database.getId(), 1, "关系模型与范式");

        SysUser admin = user("admin", "系统管理员", "ADMIN", software.getId(), password);
        SysUser teacher = user("teacher", "王老师", "TEACHER", software.getId(), password);
        SysUser teacher2 = user("teacher2", "陈老师", "TEACHER", computer.getId(), password);
        SysUser student = user("student", "李同学", "STUDENT", software.getId(), password);
        SysUser student2 = user("student2", "张同学", "STUDENT", software.getId(), password);
        SysUser student3 = user("student3", "赵同学", "STUDENT", computer.getId(), password);
        SysUser student4 = user("student4", "孙同学", "STUDENT", software.getId(), password);

        offering(javaWeb.getId(), "2026-2027-1", "软件 2301", teacher.getId());
        offering(database.getId(), "2026-2027-1", "软件 2301", teacher.getId());
        offering(machineLearning.getId(), "2026-2027-1", "计科 2301", teacher2.getId());

        CompetitionCategory blueBridge = competition("蓝桥杯全国软件和信息技术专业人才大赛", "国家级", software.getId());
        CompetitionCategory design = competition("中国大学生计算机设计大赛", "国家级", computer.getId());
        competition("全国大学生信息安全竞赛", "国家级", null);

        Resource r1 = resource("TEACHING", "COURSEWARE", "Spring Boot 第 3 章 拦截器课件", javaWeb.getId(), null,
                teacher.getId(), "v1.0", "Spring Boot,拦截器,权限", "APPROVED", 128, 32, 15);
        Resource r2 = resource("TEACHING", "LAB_GUIDE", "MyBatis 实验指导书", javaWeb.getId(), null,
                teacher.getId(), "v1.2", "MyBatis,实验,数据库", "APPROVED", 96, 41, 12);
        Resource r3 = resource("TEACHING", "CODE_SAMPLE", "Spring Boot 登录与 JWT 示例代码", javaWeb.getId(), null,
                teacher.getId(), "v1.0", "Spring Boot,JWT,登录", "APPROVED", 210, 88, 30);
        Resource r4 = resource("TEACHING", "TRAINING_DOC", "数据库课程设计实训文档", database.getId(), null,
                teacher.getId(), "v1.0", "数据库,课程设计,实训", "APPROVED", 54, 9, 4);
        bindChapter(r1, ch1.getId());
        bindChapter(r2, ch2.getId());
        bindChapter(r3, ch3.getId());
        bindChapter(r4, ch4.getId());
        resource("TEACHING", "EXAM_PAPER", "机器学习导论期末试卷（A 卷）", machineLearning.getId(), null,
                teacher.getId(), "2025-2026-1", "机器学习,试卷", "PENDING", 0, 0, 0);
        Resource r6 = resource("COMPETITION", "PAST_PAPER", "蓝桥杯 Java 组历年真题（2020-2025）", null, blueBridge.getId(),
                admin.getId(), "2025", "蓝桥杯,真题,Java", "APPROVED", 320, 150, 62);
        resource("COMPETITION", "PREP_HANDOUT", "蓝桥杯算法备赛讲义", null, blueBridge.getId(),
                teacher.getId(), "v2.0", "蓝桥杯,算法,备赛", "APPROVED", 180, 70, 25);
        resource("COMPETITION", "AWARD_CASE", "计算机设计大赛获奖案例集", null, design.getId(),
                admin.getId(), "2025", "计算机设计大赛,获奖,案例", "APPROVED", 88, 20, 10);
        resource("COMPETITION", "NOTICE", "2026 年蓝桥杯报名通知", null, blueBridge.getId(),
                admin.getId(), "2026", "蓝桥杯,通知", "PENDING", 0, 0, 0);

        // 给演示学生制造行为数据，形成可计算的用户-物品共现矩阵，方便观察协同过滤效果
        behavior(student.getId(), r1.getId(), "VIEW");
        behavior(student.getId(), r1.getId(), "FAVORITE");
        behavior(student.getId(), r3.getId(), "DOWNLOAD");
        behavior(student.getId(), r3.getId(), "VIEW");
        behavior(student.getId(), r6.getId(), "DOWNLOAD");
        behavior(student2.getId(), r1.getId(), "DOWNLOAD");
        behavior(student2.getId(), r2.getId(), "VIEW");
        behavior(student2.getId(), r2.getId(), "FAVORITE");
        behavior(student3.getId(), r2.getId(), "DOWNLOAD");
        behavior(student3.getId(), r3.getId(), "VIEW");
        behavior(student3.getId(), r4.getId(), "FAVORITE");
        behavior(student4.getId(), r1.getId(), "VIEW");
        behavior(student4.getId(), r2.getId(), "DOWNLOAD");
        behavior(student4.getId(), r6.getId(), "VIEW");

        link("Spring 官方文档", "https://spring.io/projects/spring-boot", "Spring Boot,官方文档", teacher.getId());
        link("MySQL 8.0 参考手册", "https://dev.mysql.com/doc/refman/8.0/en/", "MySQL,数据库", teacher.getId());
        link("蓝桥杯官方练习系统", "https://www.lanqiao.cn/", "蓝桥杯,刷题", admin.getId());

        log.info("演示数据初始化完成：admin/teacher/teacher2/student/student2/student3/student4，初始密码见 SEED_PASSWORD");
        if ("123456".equals(properties.getSeed().getPassword())) {
            log.warn("当前使用默认演示密码 123456，正式部署前请通过 SEED_PASSWORD 环境变量修改");
        }
    }

    private Specialty specialty(String name, String code) {
        Specialty specialty = new Specialty();
        specialty.setName(name);
        specialty.setCode(code);
        specialty.setCreatedAt(LocalDateTime.now());
        specialtyMapper.insert(specialty);
        return specialty;
    }

    private Course course(Long specialtyId, String code, String name, String description) {
        Course course = new Course();
        course.setSpecialtyId(specialtyId);
        course.setCode(code);
        course.setName(name);
        course.setDescription(description);
        course.setCreatedAt(LocalDateTime.now());
        courseMapper.insert(course);
        return course;
    }

    private Chapter chapter(Long courseId, int sortNo, String title) {
        Chapter chapter = new Chapter();
        chapter.setCourseId(courseId);
        chapter.setSortNo(sortNo);
        chapter.setTitle(title);
        chapter.setCreatedAt(LocalDateTime.now());
        chapterMapper.insert(chapter);
        return chapter;
    }

    private void bindChapter(Resource resource, Long chapterId) {
        resource.setChapterId(chapterId);
        resourceMapper.updateById(resource);
    }

    private void offering(Long courseId, String semester, String className, Long teacherId) {
        CourseOffering offering = new CourseOffering();
        offering.setCourseId(courseId);
        offering.setSemester(semester);
        offering.setClassName(className);
        offering.setTeacherId(teacherId);
        offering.setStatus("OPEN");
        offering.setCreatedAt(LocalDateTime.now());
        offeringMapper.insert(offering);
    }

    private CompetitionCategory competition(String name, String level, Long directionId) {
        CompetitionCategory category = new CompetitionCategory();
        category.setName(name);
        category.setLevel(level);
        category.setCourseDirectionId(directionId);
        category.setCreatedAt(LocalDateTime.now());
        competitionMapper.insert(category);
        return category;
    }

    private SysUser user(String username, String realName, String role, Long specialtyId, String passwordHash) {
        SysUser user = new SysUser();
        user.setUsername(username);
        user.setRealName(realName);
        user.setRole(role);
        user.setSpecialtyId(specialtyId);
        user.setStatus("ACTIVE");
        user.setPasswordHash(passwordHash);
        user.setCreatedAt(LocalDateTime.now());
        userMapper.insert(user);
        return user;
    }

    private Resource resource(String type, String category, String title, Long courseId, Long competitionId,
                              Long uploaderId, String version, String tags, String auditStatus,
                              int views, int downloads, int favorites) {
        Resource resource = new Resource();
        resource.setType(type);
        resource.setCategory(category);
        resource.setTitle(title);
        resource.setDescription(title + "，用于演示数据");
        resource.setCourseId(courseId);
        resource.setCompetitionCategoryId(competitionId);
        resource.setUploaderId(uploaderId);
        resource.setVersion(version);
        resource.setTags(tags);
        resource.setAuditStatus(auditStatus);
        resource.setShelfStatus("APPROVED".equals(auditStatus) ? "ON" : "OFF");
        resource.setViewCount(views);
        resource.setDownloadCount(downloads);
        resource.setFavoriteCount(favorites);
        resource.setCreatedAt(LocalDateTime.now().minusDays((long) (Math.random() * 20)));
        resource.setUpdatedAt(LocalDateTime.now());
        resourceMapper.insert(resource);
        return resource;
    }

    private void behavior(Long userId, Long resourceId, String type) {
        UserBehavior behavior = new UserBehavior();
        behavior.setUserId(userId);
        behavior.setResourceId(resourceId);
        behavior.setBehaviorType(type);
        behavior.setCreatedAt(LocalDateTime.now());
        behaviorMapper.insert(behavior);
    }

    private void link(String title, String url, String tags, Long submitterId) {
        ExternalLink link = new ExternalLink();
        link.setTitle(title);
        link.setUrl(url);
        link.setTags(tags);
        link.setSubmitterId(submitterId);
        link.setStatus("APPROVED");
        link.setFavoriteCount(0);
        link.setCreatedAt(LocalDateTime.now());
        linkMapper.insert(link);
    }
}
