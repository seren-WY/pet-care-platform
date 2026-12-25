package com.petcare.dto;

import lombok.Data;

@Data
public class CancelApplyDTO {
    private Long orderId;
    private Long applyUserId;
    private String applyRole; // PET_OWNER / SITTER
    private String reason;
}