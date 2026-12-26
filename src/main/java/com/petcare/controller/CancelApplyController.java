package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.CancelApplyDTO;
import com.petcare.entity.CancelApply;
import com.petcare.service.CancelApplyService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/cancel-apply")
public class CancelApplyController {

    private final CancelApplyService cancelApplyService;

    public CancelApplyController(CancelApplyService cancelApplyService) {
        this.cancelApplyService = cancelApplyService;
    }

    @PostMapping
    public Result<CancelApply> apply(@RequestBody CancelApplyDTO dto) {
        return Result.success(cancelApplyService.apply(dto));
    }

    @PostMapping("/{id}/audit")
    public Result<Void> audit(@PathVariable Long id,
                              @RequestParam Boolean pass,
                              @RequestParam(required = false) String remark,
                              @RequestParam(defaultValue="false") boolean reassign) {
        cancelApplyService.audit(id, pass, remark, reassign);
        return Result.success();
    }
}
