package com.petcare.dto;

import lombok.Data;
import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
public class OrderCreateDTO {
    private Long ownerId;
    private Long serviceTypeId;
    private Long petId;
    private LocalDateTime appointmentTime;
    private String accessMethod;
    private BigDecimal amount;

    private String mentalState;
    private String skinWound;
    private String vomitDiarrhea;
    private String medicationRecord;
}