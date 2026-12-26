package com.petcare.dto;

import lombok.Data;

@Data
public class HandoverCheckDTO {
    private Long orderId;
    private Long sitterId;
    private String checkResult;
    private String diffDescription;
    private String photoUrl;
}