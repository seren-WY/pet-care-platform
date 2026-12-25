package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("cancel_apply")
public class CancelApply {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long applyUserId;
    private String applyRole;
    private String reason;
    private String status;
    private String auditRemark;
    private LocalDateTime createTime;
}