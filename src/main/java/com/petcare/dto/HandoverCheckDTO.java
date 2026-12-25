package com.petcare.dto;

import lombok.Data;

@Data
public class HandoverCheckDTO {
    private Long orderId;
    private Long sitterId;
    private String checkResult;      // SAME / DIFF
    private String diffDescription;  // 差异说明
    private String photoUrl;
}