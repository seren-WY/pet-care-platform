package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.entity.ServiceType;
import com.petcare.mapper.ServiceTypeMapper;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/service-type")
public class ServiceTypeController {

    private final ServiceTypeMapper serviceTypeMapper;

    public ServiceTypeController(ServiceTypeMapper serviceTypeMapper) {
        this.serviceTypeMapper = serviceTypeMapper;
    }

    @GetMapping("/list")
    public Result<List<ServiceType>> list() {
        return Result.success(serviceTypeMapper.selectList(null));
    }
}