package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.ServiceRecord;
import com.petcare.service.ServiceRecordService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/service-record")
public class ServiceRecordController {

    private final ServiceRecordService serviceRecordService;

    public ServiceRecordController(ServiceRecordService serviceRecordService) {
        this.serviceRecordService = serviceRecordService;
    }

    @PostMapping("/{orderId}/start")
    public Result<ServiceRecord> start(@PathVariable Long orderId, @RequestParam Long sitterId) {
        return Result.success(serviceRecordService.start(orderId, sitterId));
    }

    @PostMapping("/finish")
    public Result<ServiceRecord> finish(@RequestBody ServiceRecordDTO dto) {
        return Result.success(serviceRecordService.finish(dto));
    }
}