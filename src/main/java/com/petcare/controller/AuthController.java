package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.LoginDTO;
import com.petcare.dto.RegisterDTO;
import com.petcare.entity.User;
import com.petcare.service.AuthService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping("/register")
    public Result<User> register(@RequestBody RegisterDTO dto) {
        return Result.success(authService.register(dto));
    }

    @PostMapping("/login")
    public Result<User> login(@RequestBody LoginDTO dto) {
        return Result.success(authService.login(dto));
    }

    @PostMapping("/real-name/{userId}")
    public Result<Void> realName(@PathVariable Long userId) {
        authService.submitRealName(userId);
        return Result.success();
    }
}