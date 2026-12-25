package com.petcare.service;

import com.petcare.dto.ReportConfirmDTO;
import com.petcare.dto.ServiceRecordDTO;
import com.petcare.entity.ServiceReport;

public interface ReportService {
    ServiceReport generateAndCheck(ServiceRecordDTO dto);
    ServiceReport getByOrder(Long orderId);
    void confirm(ReportConfirmDTO dto);
}