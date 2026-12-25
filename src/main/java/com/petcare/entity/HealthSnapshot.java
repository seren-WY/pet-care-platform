package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("health_snapshot")
public class HealthSnapshot {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long petId;
    private String mentalState;
    private String skinWound;
    private String vomitDiarrhea;
    private String medicationRecord;
    private LocalDateTime createTime;
}