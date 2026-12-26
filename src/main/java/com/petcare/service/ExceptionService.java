package com.petcare.service;

import com.petcare.dto.ExceptionReportDTO;
import com.petcare.entity.ExceptionReport;

public interface ExceptionService {
    ExceptionReport report(ExceptionReportDTO dto);
    void intervene(Long id);
    void handle(Long exceptionId, String result, String action);
}
