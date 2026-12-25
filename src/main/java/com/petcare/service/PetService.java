package com.petcare.service;

import com.petcare.dto.PetDTO;
import com.petcare.entity.Pet;
import java.util.List;

public interface PetService {
    Pet create(PetDTO dto);
    List<Pet> listByOwner(Long ownerId);
}