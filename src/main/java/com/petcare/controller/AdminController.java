package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.AuditDTO;
import com.petcare.entity.*;
import com.petcare.service.AdminService;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AdminService adminService;

    public AdminController(AdminService adminService) {
        this.adminService = adminService;
    }

    @GetMapping("/low-score-orders")
    public Result<List<ServiceOrder>> lowScoreOrders() {
        return Result.success(adminService.listLowScoreOrders());
    }

    @GetMapping("/exceptions")
    public Result<List<ExceptionReport>> exceptions() {
        return Result.success(adminService.listExceptions());
    }

    @GetMapping("/cancel-applies")
    public Result<List<CancelApply>> cancelApplies() {
        return Result.success(adminService.listCancelApplies());
    }

    @PostMapping("/cancel-applies/{id}/audit")
    public Result<Void> auditCancel(@PathVariable Long id, @RequestBody AuditDTO dto) {
        adminService.auditCancel(id, dto.getPass(), dto.getRemark(), dto.isReassign());
        return Result.success();
    }

    @PostMapping("/users/{id}/audit")
    public Result<Void> auditUser(@PathVariable Long id, @RequestParam Integer auditStatus) {
        adminService.auditUser(id, auditStatus);
        return Result.success();
    }
}
