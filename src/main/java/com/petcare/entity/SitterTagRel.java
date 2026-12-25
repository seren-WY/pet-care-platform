package com.petcare.entity;

import com.baomidou.mybatisplus.annotation.*;
import lombok.Data;

@Data
@TableName("sitter_tag_rel")
public class SitterTagRel {
    @TableId(type = IdType.AUTO)
    private Long id;
    private Long sitterId;
    private Long tagId;
}