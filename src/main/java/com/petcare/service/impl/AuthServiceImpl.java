package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.common.Passwords;
import com.petcare.config.CurrentUser;
import com.petcare.config.LoginSessions;
import com.petcare.dto.LoginDTO;
import com.petcare.dto.RegisterDTO;
import com.petcare.entity.User;
import com.petcare.mapper.UserMapper;
import com.petcare.service.AuthService;
import com.petcare.service.Profiles;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import static com.petcare.common.Rules.*;

@Service
@RequiredArgsConstructor
public class AuthServiceImpl implements AuthService {
    private final UserMapper users;
    private final LoginSessions sessions;
    private final Profiles profiles;

    private User byName(String name) {
        return users.selectOne(new LambdaQueryWrapper<User>().eq(User::getUsername, text(name, 50, "用户名")));
    }
    @Override
    public User register(RegisterDTO dto) {
        require("SITTER".equals(dto.getRole()) || "PET_OWNER".equals(dto.getRole()), "注册身份无效");
        require(dto.getPhone() != null && dto.getPhone().matches("1[0-9]{10}"), "请填写正确的手机号");
        require(byName(dto.getUsername()) == null, "用户名已存在");
        text(dto.getPassword(), 100, "密码");
        User user = new User();
        user.setUsername(dto.getUsername().trim());
        user.setPassword(Passwords.encode(dto.getPassword()));
        user.setRole(dto.getRole());
        user.setPhone(dto.getPhone());
        user.setAuditStatus(0);
        user.setRealNameStatus(0);
        users.insert(user);
        return user;
    }

    @Override
    public User login(LoginDTO dto) {
        text(dto.getPassword(), 100, "密码");
        User user = byName(dto.getUsername());
        require(user != null && Passwords.matches(dto.getPassword(), user.getPassword()), "用户名或密码错误");
        if (Passwords.legacy(user.getPassword())) {
            User update = new User();
            update.setId(user.getId());
            update.setPassword(Passwords.encode(dto.getPassword()));
            users.updateById(update);
        }
        profiles.enrich(user);
        user.setToken(sessions.open(user.getId()));
        return user;
    }

    @Override
    public void submitRealName(Long userId) {
        CurrentUser.self(userId);
        User update = new User();
        update.setId(userId);
        update.setRealNameStatus(1);
        users.updateById(update);
    }
}
