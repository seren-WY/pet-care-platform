package com.petcare.dto;

import lombok.Data;

@Data
public class AuditDTO {
    private Boolean pass;
    private String remark;
    private boolean reassign;
}
