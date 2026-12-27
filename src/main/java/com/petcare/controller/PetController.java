package com.petcare.controller;

import com.baomidou.mybatisplus.core.conditions.query.QueryWrapper;
import com.petcare.common.Result;
import com.petcare.config.CurrentUser;
import com.petcare.dto.PetDTO;
import com.petcare.entity.Pet;
import com.petcare.entity.ServiceOrder;
import com.petcare.mapper.PetMapper;
import com.petcare.mapper.ServiceOrderMapper;
import com.petcare.service.PetService;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.BeanUtils;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import java.util.List;
import static com.petcare.common.Rules.*;

@RestController
@RequestMapping("/api/pet")
@RequiredArgsConstructor
public class PetController {
    private final PetService service;
    private final PetMapper pets;
    private final ServiceOrderMapper orders;
    public record Removal(Long id, Long ownerId) {}

    private void validate(PetDTO d) {
        CurrentUser.role("PET_OWNER");
        CurrentUser.self(d.getOwnerId());
        d.setName(text(d.getName(), 50, "宠物名字"));
        require(List.of("CAT", "DOG", "OTHER").contains(String.valueOf(d.getType())), "请选择宠物种类");
        d.setCustomType("OTHER".equals(d.getType()) ? text(d.getCustomType(), 20, "宠物种类") : "");
        require(d.getAge() != null && d.getAge() >= 0, "请填写宠物年龄");
        require(d.getMedicationNote() == null || d.getMedicationNote().length() <= 255, "喂养要求最多255字");
        require(d.getAllergyNote() == null || d.getAllergyNote().length() <= 255, "备注最多255字");
    }

    @PostMapping
    public Result<Pet> create(@RequestBody PetDTO dto) {
        validate(dto);
        return Result.success(service.create(dto));
    }
    @GetMapping("/list")
    public Result<List<Pet>> list(@RequestParam Long ownerId) {
        CurrentUser.role("PET_OWNER");
        CurrentUser.self(ownerId);
        return Result.success(service.listByOwner(ownerId));
    }
    private Pet owned(Long id) {
        CurrentUser.role("PET_OWNER");
        Pet p = pets.selectOne(new QueryWrapper<Pet>().eq("id",id).last("FOR UPDATE"));
        require(p != null, "宠物档案不存在");
        CurrentUser.self(p.getOwnerId());
        return p;
    }
    @Transactional
    @PostMapping("/edit")
    public Result<Pet> edit(@RequestBody PetDTO dto) {
        validate(dto);
        Pet p = owned(dto.getId());
        BeanUtils.copyProperties(dto,p);
        pets.updateById(p);
        return Result.success(p);
    }
    @Transactional
    @PostMapping("/remove")
    public Result<Void> remove(@RequestBody Removal dto) {
        CurrentUser.self(dto.ownerId());
        Pet p = owned(dto.id());
        require(orders.selectCount(new QueryWrapper<ServiceOrder>().eq("pet_id",p.getId())) == 0,
                "该档案已关联订单，需保留历史记录，可修改档案");
        pets.deleteById(p.getId());
        return Result.success();
    }
}
