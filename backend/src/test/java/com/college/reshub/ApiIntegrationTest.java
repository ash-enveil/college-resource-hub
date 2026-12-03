package com.college.reshub;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;
import org.springframework.transaction.annotation.Transactional;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * 主链路集成测试：登录鉴权、检索、上传-审核-上架、外链审核、推荐降级、用户信息脱敏。
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Test
    @DisplayName("登录后可检索已上架资源")
    void loginAndSearch() throws Exception {
        String token = login("student");
        mvc.perform(get("/api/resources").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.total").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("未登录访问受保护接口返回 401")
    void unauthorized() throws Exception {
        mvc.perform(get("/api/resources")).andExpect(status().isUnauthorized());
    }

    @Test
    @DisplayName("推荐服务不可用时自动降级到热门榜单")
    void recommendFallback() throws Exception {
        String token = login("student");
        mvc.perform(get("/api/recommend").param("topN", "5").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.source").value(org.hamcrest.Matchers.startsWith("fallback")))
                .andExpect(jsonPath("$.data.items").isArray())
                .andExpect(jsonPath("$.data.items.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("教师上传资源后管理员审核并上架，学生可见")
    void uploadAuditShelf() throws Exception {
        String teacher = login("teacher");
        String admin = login("admin");
        long courseId = firstId("/api/catalog/courses", admin);
        String resourceId = uploadMarkdown(teacher, courseId);

        mvc.perform(post("/api/admin/resources/" + resourceId + "/audit")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"remark\":\"内容合规\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.auditStatus").value("APPROVED"));

        mvc.perform(post("/api/admin/resources/" + resourceId + "/shelf")
                        .param("on", "true")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.shelfStatus").value("ON"));

        String student = login("student");
        mvc.perform(get("/api/resources").param("keyword", "集成测试课件")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records[0].id").value(Integer.parseInt(resourceId)));
    }

    @Test
    @DisplayName("学生提交外链进入待审核，管理员审核通过后可见")
    void linkAuditFlow() throws Exception {
        String student = login("student");
        MvcResult created = mvc.perform(post("/api/links")
                        .header("Authorization", "Bearer " + student)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"title\":\"Spring 官方指南\",\"url\":\"https://spring.io/guides\",\"tags\":\"Spring,指南\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andReturn();
        long linkId = objectMapper.readTree(created.getResponse().getContentAsString())
                .path("data").path("id").asLong();

        String admin = login("admin");
        mvc.perform(post("/api/admin/links/" + linkId + "/audit")
                        .header("Authorization", "Bearer " + admin)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"action\":\"APPROVE\",\"remark\":\"可用\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.status").value("APPROVED"));

        mvc.perform(get("/api/links").param("keyword", "Spring")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].id").value((int) linkId));
    }

    @Test
    @DisplayName("用户列表不返回密码哈希")
    void userListHidesPassword() throws Exception {
        String admin = login("admin");
        mvc.perform(get("/api/admin/users").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.records").isArray())
                .andExpect(jsonPath("$.data.records[0].passwordHash").doesNotExist());
    }

    @Test
    @DisplayName("上传前查重能提示相似标题")
    void similarityHint() throws Exception {
        String teacher = login("teacher");
        mvc.perform(get("/api/resources/similar-hint")
                        .param("title", "Spring Boot 第 3 章 拦截器课件（修订版）")
                        .param("tags", "Spring Boot,拦截器,权限")
                        .param("type", "TEACHING")
                        .header("Authorization", "Bearer " + teacher))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("学生不能访问管理员接口")
    void studentForbidden() throws Exception {
        String student = login("student");
        mvc.perform(get("/api/admin/stats/overview").header("Authorization", "Bearer " + student))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("低活跃清单可导出 CSV")
    void exportCsv() throws Exception {
        String admin = login("admin");
        mvc.perform(get("/api/admin/stats/low-activity/export")
                        .param("limit", "5")
                        .header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("章节资源地图返回覆盖率与章节节点")
    void courseMap() throws Exception {
        String student = login("student");
        long courseId = firstId("/api/catalog/courses", student);
        mvc.perform(get("/api/catalog/courses/" + courseId + "/map")
                        .header("Authorization", "Bearer " + student))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.coverageRate").value(100.0))
                .andExpect(jsonPath("$.data.nodes.length()").value(org.hamcrest.Matchers.greaterThan(0)));
    }

    @Test
    @DisplayName("仍有资源的章节不允许删除")
    void cannotDeleteChapterWithResources() throws Exception {
        String admin = login("admin");
        mvc.perform(delete("/api/catalog/chapters/1").header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.not(0)));
    }

    @Test
    @DisplayName("仍有资源的用户不允许删除，避免产生孤儿数据")
    void cannotDeleteUserWithResources() throws Exception {
        String admin = login("admin");
        MvcResult result = mvc.perform(get("/api/admin/users").param("keyword", "teacher")
                        .header("Authorization", "Bearer " + admin))
                .andReturn();
        long teacherId = objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("records").get(0).path("id").asLong();
        mvc.perform(delete("/api/admin/users/" + teacherId).header("Authorization", "Bearer " + admin))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(org.hamcrest.Matchers.not(0)))
                .andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.containsString("资源")));
    }

    private String login(String username) throws Exception {
        MvcResult result = mvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"username\":\"" + username + "\",\"password\":\"123456\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value(0))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").path("token").asText();
    }

    private long firstId(String path, String token) throws Exception {
        MvcResult result = mvc.perform(get(path).header("Authorization", "Bearer " + token))
                .andReturn();
        JsonNode body = objectMapper.readTree(result.getResponse().getContentAsString());
        return body.path("data").get(0).path("id").asLong();
    }

    private String uploadMarkdown(String token, long courseId) throws Exception {
        MockMultipartFile file = new MockMultipartFile("file", "integration.md",
                "text/markdown", "# 集成测试课件".getBytes());
        MvcResult result = mvc.perform(multipart("/api/resources")
                        .file(file)
                        .param("type", "TEACHING")
                        .param("category", "COURSEWARE")
                        .param("title", "集成测试课件")
                        .param("courseId", String.valueOf(courseId))
                        .param("tags", "测试,课件")
                        .header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.resource.auditStatus").value("PENDING"))
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString())
                .path("data").path("resource").path("id").asText();
    }
}
