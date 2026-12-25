package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.HandoverCheckDTO;
import com.petcare.service.HandoverService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/handover")
public class HandoverController {

    private final HandoverService handoverService;

    public HandoverController(HandoverService handoverService) {
        this.handoverService = handoverService;
    }

    @PostMapping("/check")
    public Result<Void> check(@RequestBody HandoverCheckDTO dto) {
        handoverService.handoverCheck(dto);
        return Result.success();
    }
}