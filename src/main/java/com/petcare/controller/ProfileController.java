package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.config.CurrentUser;
import com.petcare.config.LoginSessions;
import com.petcare.entity.User;
import com.petcare.service.Profiles;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.*;
import java.util.List;

@RestController
@RequiredArgsConstructor
@RequestMapping("/api")
public class ProfileController {
    private final Profiles profiles;
    private final LoginSessions sessions;
    @GetMapping("/auth/me")
    public Result<User> me() {
        return Result.success(profiles.enrich(CurrentUser.get()));
    }
    @PostMapping("/auth/logout")
    public Result<Void> logout(@RequestHeader("Authorization") String auth) {
        sessions.close(auth);
        return Result.success();
    }
    @PostMapping("/auth/tags")
    public Result<Void> tags(@RequestBody List<String> tags) {
        profiles.tags(tags);
        return Result.success();
    }
    @GetMapping("/admin/users")
    public Result<?> users(@RequestParam(defaultValue = "false") boolean approved) {
        return Result.success(profiles.candidates(approved));
    }
}
