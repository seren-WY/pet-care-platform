package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@TableName("service_order")
public class ServiceOrder {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ownerId;
    private Long sitterId;
    private Long serviceTypeId;
    private Long petId;
    private String status;
    private LocalDateTime appointmentTime;
    private String accessMethod;
    private BigDecimal amount;
    private Integer settleStatus;
    private LocalDateTime createTime;
}