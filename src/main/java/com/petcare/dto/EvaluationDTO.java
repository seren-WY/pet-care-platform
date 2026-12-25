package com.petcare.dto;

import lombok.Data;

@Data
public class EvaluationDTO {
    private Long orderId;
    private Long ownerId;
    private Long sitterId;
    private String content;
    private Integer attitudeScore;
    private Integer completionScore;
}