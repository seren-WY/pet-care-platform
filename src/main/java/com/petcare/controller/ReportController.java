package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.ReportConfirmDTO;
import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.ServiceReport;
import com.petcare.service.ReportService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/report")
public class ReportController {

    private final ReportService reportService;

    public ReportController(ReportService reportService) {
        this.reportService = reportService;
    }

    @PostMapping("/generate")
    public Result<ServiceReport> generate(@RequestBody ServiceRecordDTO dto) {
        return Result.success(reportService.generateAndCheck(dto));
    }

    @GetMapping("/order/{orderId}")
    public Result<ServiceReport> get(@PathVariable Long orderId) {
        return Result.success(reportService.getByOrder(orderId));
    }

    @PostMapping("/confirm")
    public Result<Void> confirm(@RequestBody ReportConfirmDTO dto) {
        reportService.confirm(dto);
        return Result.success();
    }
}