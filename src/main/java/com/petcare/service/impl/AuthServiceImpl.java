package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.common.BizException;
import com.petcare.dto.LoginDTO;
import com.petcare.dto.RegisterDTO;
import com.petcare.entity.User;
import com.petcare.mapper.UserMapper;
import com.petcare.service.AuthService;
import org.springframework.stereotype.Service;

@Service
public class AuthServiceImpl implements AuthService {

    private final UserMapper userMapper;

    public AuthServiceImpl(UserMapper userMapper) {
        this.userMapper = userMapper;
    }

    @Override
    public User register(RegisterDTO dto) {
        Long count = userMapper.selectCount(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername()));
        if (count > 0) {
            throw new BizException("用户名已存在");
        }

        User u = new User();
        u.setUsername(dto.getUsername());
        u.setPassword(dto.getPassword());
        u.setPhone(dto.getPhone());
        u.setRole(dto.getRole());
        u.setRealNameStatus(0);
        u.setAuditStatus(0);
        userMapper.insert(u);
        return u;
    }

    @Override
    public User login(LoginDTO dto) {
        User u = userMapper.selectOne(new LambdaQueryWrapper<User>()
                .eq(User::getUsername, dto.getUsername())
                .eq(User::getPassword, dto.getPassword()));
        if (u == null) {
            throw new BizException("用户名或密码错误");
        }
        return u;
    }

    @Override
    public void submitRealName(Long userId) {
        User u = userMapper.selectById(userId);
        if (u == null) {
            throw new BizException("用户不存在");
        }
        u.setRealNameStatus(1);
        userMapper.updateById(u);
    }
}