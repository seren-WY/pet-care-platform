package com.petcare.service.impl;

import com.baomidou.mybatisplus.core.conditions.query.LambdaQueryWrapper;
import com.petcare.dto.PetDTO;
import com.petcare.entity.Pet;
import com.petcare.mapper.PetMapper;
import com.petcare.service.PetService;
import org.springframework.stereotype.Service;

import java.util.List;

@Service
public class PetServiceImpl implements PetService {

    private final PetMapper petMapper;

    public PetServiceImpl(PetMapper petMapper) {
        this.petMapper = petMapper;
    }

    @Override
    public Pet create(PetDTO dto) {
        Pet p = new Pet();
        p.setOwnerId(dto.getOwnerId());
        p.setName(dto.getName());
        p.setType(dto.getType());
        p.setCustomType(dto.getCustomType());
        p.setAge(dto.getAge());
        p.setIsTimid(dto.getIsTimid());
        p.setIsAggressive(dto.getIsAggressive());
        p.setMedicationNote(dto.getMedicationNote());
        p.setAllergyNote(dto.getAllergyNote());
        petMapper.insert(p);
        return p;
    }

    @Override
    public List<Pet> listByOwner(Long ownerId) {
        return petMapper.selectList(new LambdaQueryWrapper<Pet>()
                .eq(Pet::getOwnerId, ownerId));
    }
}