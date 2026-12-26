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
    @TableField(exist = false) private Pet pet;
    @TableField(exist = false) private HealthSnapshot healthSnapshot;
    @TableField(exist = false) private java.util.Map<String,Object> handover;
    @TableField(exist = false) private Integer trustScore;
    @TableField(exist = false) private boolean cancelPending;
    @TableField(exist = false) private LocalDateTime acceptDeadline;
    @TableField(exist = false) private java.util.List<java.util.Map<String,Object>> events;
    @TableField(exist = false) private java.util.List<java.util.Map<String,Object>> applications;
    @TableField(exist = false) private java.util.List<java.util.Map<String,Object>> credentialViews;
    @TableField(exist = false) private Long activeSeconds;
    @TableField(exist = false) private LocalDateTime serverTime;
    @TableField(exist = false) private Long originalOrderId;
    @TableField(exist = false) private Long previousSitterId;
    @TableField(exist = false) private Long replacementOrderId;
    @TableField(exist = false) private String credentialStatus;
    @TableField(exist = false) private java.time.LocalDateTime credentialFrom;
    @TableField(exist = false) private java.time.LocalDateTime credentialUntil;
}
