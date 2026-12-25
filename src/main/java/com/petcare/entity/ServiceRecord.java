package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("service_record")
public class ServiceRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long sitterId;
    private LocalDateTime checkinTime;
    private LocalDateTime checkoutTime;
    private Integer duration;
    private String status;
}