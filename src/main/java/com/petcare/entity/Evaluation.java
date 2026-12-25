package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("evaluation")
public class Evaluation {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long orderId;
    private Long ownerId;
    private Long sitterId;
    private String content;
    private Integer attitudeScore;
    private Integer completionScore;
    private LocalDateTime createTime;
}