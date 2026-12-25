package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("service_report")
public class ServiceReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long serviceRecordId;
    private Long orderId;
    private Integer photoCount;
    private String checklistJson;
    private String remark;
    private Integer exceptionFlag;
    private LocalDateTime createTime;
}