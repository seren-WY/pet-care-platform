package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("user")
public class User {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String username;
    private String password;
    private String phone;
    private String role;           // PET_OWNER / SITTER / ADMIN
    private Integer realNameStatus;
    private Integer auditStatus;
    private LocalDateTime createTime;
}