package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;
import java.time.LocalDateTime;

@Data
@TableName("pet")
public class Pet {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long ownerId;
    private String name;
    private String type;
    private String customType;
    private Integer age;
    private Integer isTimid;
    private Integer isAggressive;
    private String medicationNote;
    private String allergyNote;
    private LocalDateTime createTime;
}