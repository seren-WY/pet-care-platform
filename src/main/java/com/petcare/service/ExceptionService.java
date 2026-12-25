package com.petcare.service;

import com.petcare.dto.ExceptionReportDTO;
import com.petcare.entity.ExceptionReport;

public interface ExceptionService {
    ExceptionReport report(ExceptionReportDTO dto);
    void handle(Long exceptionId, String result);
}