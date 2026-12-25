package com.petcare.service;

import com.petcare.dto.LoginDTO;
import com.petcare.dto.RegisterDTO;
import com.petcare.entity.User;

public interface AuthService {
    User register(RegisterDTO dto);
    User login(LoginDTO dto);
    void submitRealName(Long userId);
}