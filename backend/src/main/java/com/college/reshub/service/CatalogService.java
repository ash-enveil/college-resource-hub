package com.college.reshub.service;

import com.baomidou.mybatisplus.core.toolkit.Wrappers;
import com.college.reshub.common.BizException;
import com.college.reshub.common.Statuses;
import com.college.reshub.dto.CatalogForms;
import com.college.reshub.entity.Chapter;
import com.college.reshub.entity.CompetitionCategory;
import com.college.reshub.entity.Course;
import com.college.reshub.entity.CourseOffering;
import com.college.reshub.entity.Resource;
import com.college.reshub.entity.Specialty;
import com.college.reshub.mapper.ChapterMapper;
import com.college.reshub.mapper.CompetitionCategoryMapper;
import com.college.reshub.mapper.CourseMapper;
import com.college.reshub.mapper.CourseOfferingMapper;
import com.college.reshub.mapper.ResourceMapper;
import com.college.reshub.mapper.SpecialtyMapper;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * 学院课程信息管理：专业方向、课程、章节、学期开课数据。
 */
@Service
@RequiredArgsConstructor
public class CatalogService {

    private static final String DEFAULT_OFFERING_STATUS = "OPEN";
    private static final int DEFAULT_SORT_NO = 1;

    private final SpecialtyMapper specialtyMapper;
    private final CourseMapper courseMapper;
    private final ChapterMapper chapterMapper;
    private final CourseOfferingMapper offeringMapper;
    private final CompetitionCategoryMapper competitionMapper;
    private final ResourceMapper resourceMapper;

    // ---------- 专业方向 ----------

    public List<Specialty> listSpecialties() {
        return specialtyMapper.selectList(Wrappers.<Specialty>lambdaQuery().orderByAsc(Specialty::getId));
    }

    public Specialty saveSpecialty(CatalogForms.SpecialtyForm form, Long id) {
        Specialty specialty = id == null ? new Specialty() : requireSpecialty(id);
        specialty.setName(form.name().trim());
        specialty.setCode(form.code());
        specialty.setDescription(form.description());
        if (id == null) {
            specialty.setCreatedAt(LocalDateTime.now());
            specialtyMapper.insert(specialty);
        } else {
            specialtyMapper.updateById(specialty);
        }
        return specialty;
    }

    @Transactional
    public void deleteSpecialty(Long id) {
        Long courses = courseMapper.selectCount(Wrappers.<Course>lambdaQuery().eq(Course::getSpecialtyId, id));
        if (courses > 0) {
            throw new BizException("该专业下仍有课程，无法删除");
        }
        specialtyMapper.deleteById(id);
    }

    // ---------- 课程 ----------

    public List<Course> listCourses(Long specialtyId) {
        return courseMapper.selectList(Wrappers.<Course>lambdaQuery()
                .eq(specialtyId != null, Course::getSpecialtyId, specialtyId)
                .orderByAsc(Course::getId));
    }

    public Course saveCourse(CatalogForms.CourseForm form, Long id) {
        if (findSpecialty(form.specialtyId()) == null) {
            throw new BizException("所属专业不存在");
        }
        Course course = id == null ? new Course() : courseMapper.selectById(id);
        if (course == null) {
            throw BizException.notFound("课程不存在");
        }
        course.setSpecialtyId(form.specialtyId());
        course.setName(form.name().trim());
        course.setCode(form.code());
        course.setDescription(form.description());
        course.setCredit(form.credit());
        if (id == null) {
            course.setCreatedAt(LocalDateTime.now());
            courseMapper.insert(course);
        } else {
            courseMapper.updateById(course);
        }
        return course;
    }

    @Transactional
    public void deleteCourse(Long id) {
        Long chapters = chapterMapper.selectCount(Wrappers.<Chapter>lambdaQuery().eq(Chapter::getCourseId, id));
        Long resources = resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery().eq(Resource::getCourseId, id));
        if (chapters > 0 || resources > 0) {
            throw new BizException("该课程下仍有章节或资源，无法删除");
        }
        courseMapper.deleteById(id);
    }

    // ---------- 章节 ----------

    public List<Chapter> listChapters(Long courseId) {
        return chapterMapper.selectList(Wrappers.<Chapter>lambdaQuery()
                .eq(Chapter::getCourseId, courseId)
                .orderByAsc(Chapter::getSortNo)
                .orderByAsc(Chapter::getId));
    }

    public Chapter saveChapter(CatalogForms.ChapterForm form, Long id) {
        if (courseMapper.selectById(form.courseId()) == null) {
            throw new BizException("章节所属课程不存在");
        }
        Chapter chapter = id == null ? new Chapter() : chapterMapper.selectById(id);
        if (chapter == null) {
            throw BizException.notFound("章节不存在");
        }
        chapter.setCourseId(form.courseId());
        chapter.setTitle(form.title().trim());
        chapter.setSortNo(form.sortNo() == null ? DEFAULT_SORT_NO : form.sortNo());
        chapter.setDescription(form.description());
        if (id == null) {
            chapter.setCreatedAt(LocalDateTime.now());
            chapterMapper.insert(chapter);
        } else {
            chapterMapper.updateById(chapter);
        }
        return chapter;
    }

    public void deleteChapter(Long id) {
        Long resources = resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getChapterId, id));
        if (resources > 0) {
            throw new BizException("该章节下仍有 " + resources + " 份资源，请先调整资源归属");
        }
        chapterMapper.deleteById(id);
    }

    /**
     * 章节资源地图：以章节为骨架聚合已上架资源，并计算资源覆盖率与缺口。
     * 原型验证用最小接口，后续可扩展为学习路径与推荐入口。
     */
    public Map<String, Object> courseMap(Long courseId) {
        Course course = courseMapper.selectById(courseId);
        if (course == null) {
            throw BizException.notFound("课程不存在");
        }
        List<Chapter> chapters = listChapters(courseId);
        List<Resource> resources = resourceMapper.selectList(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getCourseId, courseId)
                .eq(Resource::getAuditStatus, Statuses.APPROVED)
                .eq(Resource::getShelfStatus, Statuses.SHELF_ON)
                .orderByDesc(Resource::getCreatedAt));

        Map<Long, List<Resource>> grouped = resources.stream()
                .filter(resource -> resource.getChapterId() != null)
                .collect(Collectors.groupingBy(Resource::getChapterId));

        List<Map<String, Object>> nodes = new ArrayList<>(chapters.size());
        int covered = 0;
        int withoutChapter = 0;
        for (Resource resource : resources) {
            if (resource.getChapterId() == null) {
                withoutChapter++;
            }
        }
        for (Chapter chapter : chapters) {
            List<Resource> items = grouped.getOrDefault(chapter.getId(), List.of());
            if (!items.isEmpty()) {
                covered++;
            }
            nodes.add(chapterNode(chapter, items));
        }

        Map<String, Object> data = new LinkedHashMap<>();
        data.put("course", course);
        data.put("chapterCount", chapters.size());
        data.put("coveredChapterCount", covered);
        data.put("coverageRate", chapters.isEmpty() ? 0 : Math.round(covered * 1000.0 / chapters.size()) / 10.0);
        data.put("uncoveredChapterCount", chapters.size() - covered);
        data.put("resourcesWithoutChapter", (long) withoutChapter);
        data.put("nodes", nodes);
        return data;
    }

    private Map<String, Object> chapterNode(Chapter chapter, List<Resource> items) {
        Map<String, Object> node = new LinkedHashMap<>();
        node.put("chapterId", chapter.getId());
        node.put("title", chapter.getTitle());
        node.put("sortNo", chapter.getSortNo());
        node.put("description", chapter.getDescription());
        node.put("resourceCount", items.size());
        node.put("covered", !items.isEmpty());
        node.put("resources", items);
        return node;
    }

    // ---------- 学期开课 ----------

    public List<CourseOffering> listOfferings(String semester, Long courseId) {
        return offeringMapper.selectList(Wrappers.<CourseOffering>lambdaQuery()
                .eq(StringUtils.hasText(semester), CourseOffering::getSemester, semester)
                .eq(courseId != null, CourseOffering::getCourseId, courseId)
                .orderByDesc(CourseOffering::getSemester));
    }

    public CourseOffering saveOffering(CatalogForms.OfferingForm form, Long id) {
        if (courseMapper.selectById(form.courseId()) == null) {
            throw new BizException("开课课程不存在");
        }
        CourseOffering offering = id == null ? new CourseOffering() : offeringMapper.selectById(id);
        if (offering == null) {
            throw BizException.notFound("开课记录不存在");
        }
        offering.setCourseId(form.courseId());
        offering.setSemester(form.semester().trim());
        offering.setClassName(form.className());
        offering.setTeacherId(form.teacherId());
        offering.setStatus(StringUtils.hasText(form.status()) ? form.status() : DEFAULT_OFFERING_STATUS);
        if (id == null) {
            offering.setCreatedAt(LocalDateTime.now());
            offeringMapper.insert(offering);
        } else {
            offeringMapper.updateById(offering);
        }
        return offering;
    }

    public void deleteOffering(Long id) {
        offeringMapper.deleteById(id);
    }

    // ---------- 竞赛分类 ----------

    public List<CompetitionCategory> listCompetitions(Long directionId) {
        return competitionMapper.selectList(Wrappers.<CompetitionCategory>lambdaQuery()
                .eq(directionId != null, CompetitionCategory::getCourseDirectionId, directionId)
                .orderByAsc(CompetitionCategory::getId));
    }

    public CompetitionCategory saveCompetition(CatalogForms.CompetitionForm form, Long id, Long operatorId) {
        CompetitionCategory category = id == null ? new CompetitionCategory() : competitionMapper.selectById(id);
        if (category == null) {
            throw BizException.notFound("竞赛分类不存在");
        }
        category.setName(form.name().trim());
        category.setLevel(form.level());
        category.setCourseDirectionId(form.courseDirectionId());
        category.setDescription(form.description());
        if (id == null) {
            category.setCreatedBy(operatorId);
            category.setCreatedAt(LocalDateTime.now());
            competitionMapper.insert(category);
        } else {
            competitionMapper.updateById(category);
        }
        return category;
    }

    public void deleteCompetition(Long id) {
        Long resources = resourceMapper.selectCount(Wrappers.<Resource>lambdaQuery()
                .eq(Resource::getCompetitionCategoryId, id));
        if (resources > 0) {
            throw new BizException("该竞赛下仍有资料，无法删除");
        }
        competitionMapper.deleteById(id);
    }

    /**
     * 按 id 查专业，不存在返回 null；用于“新增/编辑课程”的前置校验。
     */
    private Specialty findSpecialty(Long specialtyId) {
        return specialtyId == null ? null : specialtyMapper.selectById(specialtyId);
    }

    /**
     * 按 id 取专业，不存在直接抛业务异常（编辑场景）。
     */
    private Specialty requireSpecialty(Long id) {
        Specialty specialty = specialtyMapper.selectById(id);
        if (specialty == null) {
            throw BizException.notFound("专业不存在");
        }
        return specialty;
    }
}
