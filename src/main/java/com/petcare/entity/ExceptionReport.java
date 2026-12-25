package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("exception_report")
public class ExceptionReport {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long sitterId;
    private String level;
    private String description;
    private String status;
    private String handleResult;
    private LocalDateTime createTime;
}