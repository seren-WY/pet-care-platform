package com.petcare.dto;

import lombok.Data;

@Data
public class PetDTO {
    private Long ownerId;
    private String name;
    private String type;
    private String customType;
    private Integer age;
    private Integer isTimid;
    private Integer isAggressive;
    private String medicationNote;
    private String allergyNote;
    private Long id;
}
