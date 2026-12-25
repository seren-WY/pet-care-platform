package com.petcare;

import org.mybatis.spring.annotation.MapperScan;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;

@SpringBootApplication
@MapperScan("com.petcare.mapper")
public class PetCareBackendApplication {
    public static void main(String[] args) {
        SpringApplication.run(PetCareBackendApplication.class, args);
    }
}