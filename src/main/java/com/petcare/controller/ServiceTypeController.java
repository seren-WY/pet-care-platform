package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.entity.ServiceType;
import com.petcare.mapper.ServiceTypeMapper;
import com.petcare.config.CurrentUser;
import org.springframework.web.bind.annotation.*;
import java.util.List;

import static com.petcare.common.Rules.*;

@RestController
@RequestMapping("/api/service-type")
public class ServiceTypeController {

    private final ServiceTypeMapper serviceTypeMapper;

    public ServiceTypeController(ServiceTypeMapper serviceTypeMapper) {
        this.serviceTypeMapper = serviceTypeMapper;
    }

    public record Description(Long id, String description) {}

    @PostMapping("/description")
    public Result<Void> update(@RequestBody Description change) {
        CurrentUser.role("ADMIN");
        ServiceType edit = new ServiceType();
        edit.setId(change.id());
        edit.setDescription(text(change.description(),255,"服务说明"));
        require(serviceTypeMapper.updateById(edit)==1,"服务类别不存在");
        return Result.success();
    }

    @GetMapping("/list")
    public Result<List<ServiceType>> list() {
        return Result.success(serviceTypeMapper.selectList(null));
    }
}
