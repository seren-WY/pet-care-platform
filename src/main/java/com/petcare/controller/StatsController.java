package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.service.StatsService;
import com.petcare.vo.DashboardVO;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/stats")
public class StatsController {

    private final StatsService statsService;

    public StatsController(StatsService statsService) {
        this.statsService = statsService;
    }

    @GetMapping("/overview")
    public Result<DashboardVO> overview() {
        return Result.success(statsService.overview());
    }
}