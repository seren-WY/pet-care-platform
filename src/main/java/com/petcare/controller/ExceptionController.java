package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.ExceptionReportDTO;
import com.petcare.entity.ExceptionReport;
import com.petcare.service.ExceptionService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/exception")
public class ExceptionController {

    private final ExceptionService exceptionService;

    public ExceptionController(ExceptionService exceptionService) {
        this.exceptionService = exceptionService;
    }

    @PostMapping("/report")
    public Result<ExceptionReport> report(@RequestBody ExceptionReportDTO dto) {
        return Result.success(exceptionService.report(dto));
    }

    @PostMapping("/{id}/intervene")
    public Result<Void> intervene(@PathVariable Long id) {
        exceptionService.intervene(id);
        return Result.success();
    }

    @PostMapping("/{id}/handle")
    public Result<Void> handle(@PathVariable Long id, @RequestParam String result, @RequestParam(defaultValue = "") String action) {
        exceptionService.handle(id, result, action);
        return Result.success();
    }
}
