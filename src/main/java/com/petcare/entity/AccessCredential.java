package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("access_credential")
public class AccessCredential {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private String credentialStr;
    private String status;
    private LocalDateTime effectiveTime;
    private LocalDateTime expireTime;
    private LocalDateTime createTime;
}