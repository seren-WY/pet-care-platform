package com.petcare.dto;

import lombok.Data;
import java.time.LocalDateTime;

@Data
public class ServiceRecordDTO {
    private Long orderId;
    private Long sitterId;
    private LocalDateTime checkinTime;
    private LocalDateTime checkoutTime;
    private Integer duration;
    private Integer photoCount;
    private String checklistJson;
    private String remark;
}