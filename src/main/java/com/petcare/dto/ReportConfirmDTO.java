package com.petcare.dto;

import lombok.Data;

@Data
public class ReportConfirmDTO {
    private Long orderId;
    private Boolean confirm; // true 确认，false 异议
    private String remark;
}