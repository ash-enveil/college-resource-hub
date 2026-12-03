package com.college.reshub.controller;

import com.college.reshub.common.ApiResult;
import com.college.reshub.dto.CatalogForms;
import com.college.reshub.entity.Chapter;
import com.college.reshub.entity.CompetitionCategory;
import com.college.reshub.entity.Course;
import com.college.reshub.entity.CourseOffering;
import com.college.reshub.entity.Specialty;
import com.college.reshub.security.LoginUser;
import com.college.reshub.security.RequireRole;
import com.college.reshub.security.UserContext;
import com.college.reshub.service.CatalogService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@Tag(name = "课程目录", description = "专业方向、课程、章节、学期开课与竞赛分类")
@RestController
@RequestMapping("/api/catalog")
@RequiredArgsConstructor
public class CatalogController {

    private final CatalogService catalogService;

    // ---------- 专业方向 ----------

    @Operation(summary = "专业方向列表")
    @GetMapping("/specialties")
    public ApiResult<List<Specialty>> specialties() {
        return ApiResult.ok(catalogService.listSpecialties());
    }

    @Operation(summary = "新增专业方向")
    @PostMapping("/specialties")
    @RequireRole("ADMIN")
    public ApiResult<Specialty> createSpecialty(@Valid @RequestBody CatalogForms.SpecialtyForm form) {
        return ApiResult.ok(catalogService.saveSpecialty(form, null));
    }

    @Operation(summary = "编辑专业方向")
    @PutMapping("/specialties/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Specialty> updateSpecialty(@PathVariable Long id,
                                                @Valid @RequestBody CatalogForms.SpecialtyForm form) {
        return ApiResult.ok(catalogService.saveSpecialty(form, id));
    }

    @Operation(summary = "删除专业方向")
    @DeleteMapping("/specialties/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Void> deleteSpecialty(@PathVariable Long id) {
        catalogService.deleteSpecialty(id);
        return ApiResult.ok();
    }

    // ---------- 课程 ----------

    @Operation(summary = "课程列表")
    @GetMapping("/courses")
    public ApiResult<List<Course>> courses(@RequestParam(required = false) Long specialtyId) {
        return ApiResult.ok(catalogService.listCourses(specialtyId));
    }

    @Operation(summary = "新增课程")
    @PostMapping("/courses")
    @RequireRole("ADMIN")
    public ApiResult<Course> createCourse(@Valid @RequestBody CatalogForms.CourseForm form) {
        return ApiResult.ok(catalogService.saveCourse(form, null));
    }

    @Operation(summary = "编辑课程")
    @PutMapping("/courses/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Course> updateCourse(@PathVariable Long id, @Valid @RequestBody CatalogForms.CourseForm form) {
        return ApiResult.ok(catalogService.saveCourse(form, id));
    }

    @Operation(summary = "删除课程")
    @DeleteMapping("/courses/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Void> deleteCourse(@PathVariable Long id) {
        catalogService.deleteCourse(id);
        return ApiResult.ok();
    }

    // ---------- 章节 ----------

    @Operation(summary = "课程章节列表")
    @GetMapping("/courses/{courseId}/chapters")
    public ApiResult<List<Chapter>> chapters(@PathVariable Long courseId) {
        return ApiResult.ok(catalogService.listChapters(courseId));
    }

    @Operation(summary = "课程章节资源地图")
    @GetMapping("/courses/{courseId}/map")
    public ApiResult<java.util.Map<String, Object>> courseMap(@PathVariable Long courseId) {
        return ApiResult.ok(catalogService.courseMap(courseId));
    }

    @Operation(summary = "新增章节")
    @PostMapping("/chapters")
    @RequireRole({"ADMIN", "TEACHER"})
    public ApiResult<Chapter> createChapter(@Valid @RequestBody CatalogForms.ChapterForm form) {
        return ApiResult.ok(catalogService.saveChapter(form, null));
    }

    @Operation(summary = "编辑章节")
    @PutMapping("/chapters/{id}")
    @RequireRole({"ADMIN", "TEACHER"})
    public ApiResult<Chapter> updateChapter(@PathVariable Long id,
                                            @Valid @RequestBody CatalogForms.ChapterForm form) {
        return ApiResult.ok(catalogService.saveChapter(form, id));
    }

    @Operation(summary = "删除章节")
    @DeleteMapping("/chapters/{id}")
    @RequireRole({"ADMIN", "TEACHER"})
    public ApiResult<Void> deleteChapter(@PathVariable Long id) {
        catalogService.deleteChapter(id);
        return ApiResult.ok();
    }

    // ---------- 学期开课 ----------

    @Operation(summary = "学期开课列表")
    @GetMapping("/offerings")
    public ApiResult<List<CourseOffering>> offerings(@RequestParam(required = false) String semester,
                                                     @RequestParam(required = false) Long courseId) {
        return ApiResult.ok(catalogService.listOfferings(semester, courseId));
    }

    @Operation(summary = "新增学期开课")
    @PostMapping("/offerings")
    @RequireRole("ADMIN")
    public ApiResult<CourseOffering> createOffering(@Valid @RequestBody CatalogForms.OfferingForm form) {
        return ApiResult.ok(catalogService.saveOffering(form, null));
    }

    @Operation(summary = "编辑学期开课")
    @PutMapping("/offerings/{id}")
    @RequireRole("ADMIN")
    public ApiResult<CourseOffering> updateOffering(@PathVariable Long id,
                                                    @Valid @RequestBody CatalogForms.OfferingForm form) {
        return ApiResult.ok(catalogService.saveOffering(form, id));
    }

    @Operation(summary = "删除学期开课")
    @DeleteMapping("/offerings/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Void> deleteOffering(@PathVariable Long id) {
        catalogService.deleteOffering(id);
        return ApiResult.ok();
    }

    // ---------- 竞赛分类 ----------

    @Operation(summary = "竞赛分类列表")
    @GetMapping("/competitions")
    public ApiResult<List<CompetitionCategory>> competitions(@RequestParam(required = false) Long directionId) {
        return ApiResult.ok(catalogService.listCompetitions(directionId));
    }

    @Operation(summary = "新增竞赛分类")
    @PostMapping("/competitions")
    @RequireRole({"ADMIN", "TEACHER"})
    public ApiResult<CompetitionCategory> createCompetition(@Valid @RequestBody CatalogForms.CompetitionForm form) {
        LoginUser user = UserContext.require();
        return ApiResult.ok(catalogService.saveCompetition(form, null, user.id()));
    }

    @Operation(summary = "编辑竞赛分类")
    @PutMapping("/competitions/{id}")
    @RequireRole({"ADMIN", "TEACHER"})
    public ApiResult<CompetitionCategory> updateCompetition(@PathVariable Long id,
                                                            @Valid @RequestBody CatalogForms.CompetitionForm form) {
        LoginUser user = UserContext.require();
        return ApiResult.ok(catalogService.saveCompetition(form, id, user.id()));
    }

    @Operation(summary = "删除竞赛分类")
    @DeleteMapping("/competitions/{id}")
    @RequireRole("ADMIN")
    public ApiResult<Void> deleteCompetition(@PathVariable Long id) {
        catalogService.deleteCompetition(id);
        return ApiResult.ok();
    }
}
