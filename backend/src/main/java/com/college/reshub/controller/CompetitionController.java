package com.college.reshub.controller;

import com.college.reshub.common.ApiResult;
import com.college.reshub.service.CompetitionService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.Map;

@Tag(name = "竞赛备赛专区", description = "按竞赛分类聚合备赛资料")
@RestController
@RequestMapping("/api/competitions")
@RequiredArgsConstructor
public class CompetitionController {

    private final CompetitionService competitionService;

    @Operation(summary = "竞赛专区概览")
    @GetMapping
    public ApiResult<List<Map<String, Object>>> overview() {
        return ApiResult.ok(competitionService.overview());
    }

    @Operation(summary = "单个竞赛专区详情")
    @GetMapping("/{id}")
    public ApiResult<Map<String, Object>> zone(@PathVariable Long id) {
        return ApiResult.ok(competitionService.zone(id));
    }
}
