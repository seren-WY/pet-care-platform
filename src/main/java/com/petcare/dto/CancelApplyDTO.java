package com.petcare.dto;

import lombok.Data;

@Data
public class CancelApplyDTO {
    private Long orderId;
    private Long applyUserId;
    private String applyRole;
    private String reason;
}