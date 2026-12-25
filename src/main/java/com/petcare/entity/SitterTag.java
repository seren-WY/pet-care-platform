package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("sitter_tag")
public class SitterTag {
    @TableId(type = IdType.AUTO)
    private Long id;
    private String tagName;
}