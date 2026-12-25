package com.petcare.service;

import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.ServiceRecord;

public interface ServiceRecordService {
    ServiceRecord start(Long orderId, Long sitterId);
    ServiceRecord finish(ServiceRecordDTO dto);
}