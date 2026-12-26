package com.petcare.service;

import com.petcare.dto.HandoverCheckDTO;

public interface HandoverService {
    void handoverCheck(HandoverCheckDTO dto);
    void confirm(Long orderId, Long ownerId);
    java.util.Map<String,Object> view(Long orderId);
}
