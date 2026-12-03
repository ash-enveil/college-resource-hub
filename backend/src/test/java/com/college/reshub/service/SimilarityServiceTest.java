package com.college.reshub.service;

import com.college.reshub.config.AppProperties;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertTrue;

class SimilarityServiceTest {

    private final SimilarityService service = new SimilarityService(null, new AppProperties());

    @Test
    @DisplayName("标题与标签完全一致时接近 1")
    void identicalResourceScoresAlmostOne() {
        double score = service.score("Spring Boot 拦截器示例", "Spring Boot,拦截器,权限",
                "Spring Boot 拦截器示例", "Spring Boot,拦截器,权限");
        assertTrue(score > 0.99, "same resource should score ~1.0, actual=" + score);
    }

    @Test
    @DisplayName("标题只差版本号时仍应判为疑似重复")
    void versionSuffixStillHinted() {
        double score = service.score("Spring Boot 登录与 JWT 示例代码", "Spring Boot,JWT,登录",
                "Spring Boot 登录与 JWT 示例代码（第二版）", "Spring Boot,JWT,登录,示例");
        assertTrue(score > 0.8, "version suffix should stay similar, actual=" + score);
    }

    @Test
    @DisplayName("课程与竞赛无关资源不应误报")
    void unrelatedResourcesScoreLow() {
        double score = service.score("数据库原理课件", "数据库,课件",
                "蓝桥杯算法备赛讲义", "蓝桥杯,算法,备赛");
        assertTrue(score < 0.2, "unrelated resources should score low, actual=" + score);
    }

    @Test
    @DisplayName("标签完全重合时，应明显抬高综合分")
    void sharedTagsRaiseScore() {
        double titleOnly = service.score("蓝桥杯算法讲义", "",
                "蓝桥杯备赛资料", "");
        double withTags = service.score("蓝桥杯算法讲义", "蓝桥杯,算法,备赛",
                "蓝桥杯备赛资料", "蓝桥杯,算法,备赛");
        assertTrue(withTags > titleOnly + 0.15,
                "shared tags should lift score, titleOnly=" + titleOnly + ", withTags=" + withTags);
    }
}
