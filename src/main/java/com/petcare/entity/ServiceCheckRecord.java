package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("service_check_record")
public class ServiceCheckRecord {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long reportId;
    private Integer photoPass;
    private Integer timePass;
    private Integer durationPass;
    private Integer checklistPass;
    private Integer score;
    private Integer lowScoreFlag;
}