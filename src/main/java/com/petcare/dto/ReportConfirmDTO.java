package com.petcare.dto;

import lombok.Data;

@Data
public class ReportConfirmDTO {
    private Long orderId;
    private Boolean confirm;
    private String remark;
}