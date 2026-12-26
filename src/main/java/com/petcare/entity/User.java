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
    @com.fasterxml.jackson.annotation.JsonIgnore
    private String password;
    private String phone;
    private String role;
    private Integer realNameStatus;
    private Integer auditStatus;
    private LocalDateTime createTime;
    @TableField(exist = false) private String token;
    @TableField(exist = false) private java.util.List<String> tags;
    @TableField(exist = false) private Double avgScore;
}
