package com.petcare.dto;

import lombok.Data;

@Data
public class RegisterDTO {
    private String username;
    private String password;
    private String phone;
    private String role; // PET_OWNER / SITTER
}