package com.petcare.dto;

import lombok.Data;

@Data
public class ExceptionReportDTO {
    private Long orderId;
    private Long sitterId;
    private String level; // L1 / L2 / L3
    private String description;
}