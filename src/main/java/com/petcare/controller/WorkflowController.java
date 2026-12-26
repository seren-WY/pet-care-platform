package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.config.CurrentUser;
import com.petcare.service.*;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;
import java.io.IOException;
import java.util.List;
import static com.petcare.common.Rules.require;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class WorkflowController {
    private final OrderService orders;
    private final HandoverService handovers;
    private final Evidence evidence;
    public record Assignment(Long orderId, Long sitterId) {}
    public record Confirmation(Long orderId, Long ownerId, Boolean confirm) {}
    public record CredentialRequest(Long orderId) {}

    @PostMapping("/admin/assign")
    public Result<Void> assign(@RequestBody Assignment a) {
        CurrentUser.role("ADMIN");
        orders.accept(a.orderId(),a.sitterId());
        return Result.success();
    }
    @PostMapping("/handover/confirm")
    public Result<Void> confirm(@RequestBody Confirmation c) {
        require(Boolean.TRUE.equals(c.confirm()), "请确认核验差异");
        handovers.confirm(c.orderId(),c.ownerId());
        return Result.success();
    }
    @PostMapping("/credential/view")
    public Result<?> view(@RequestBody CredentialRequest c) {
        return Result.success(handovers.view(c.orderId()));
    }
    @PostMapping("/service-record/photos")
    public Result<Void> photos(@RequestParam Long orderId,@RequestParam Long sitterId,
                               @RequestParam("files") List<MultipartFile> files) throws IOException {
        evidence.save(orderId,sitterId,files);
        return Result.success();
    }
}
