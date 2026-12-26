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
    @TableField(exist = false) private LocalDateTime startTime;
    @TableField(exist = false) private LocalDateTime endTime;
    @TableField(exist = false) private Long sitterId;
    @TableField(exist = false) private Integer duration;
    @TableField(exist = false) private Integer trustScore;
    @TableField(exist = false) private Integer lowScoreFlag;
    @TableField(exist = false) private java.util.List<String> photos;
    @TableField(exist = false) private java.util.Map<String,Boolean> rules;
    @TableField(exist = false) private java.util.List<ExceptionReport> events;
}
