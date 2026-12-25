package com.petcare.service;

import com.petcare.dto.EvaluationDTO;
import com.petcare.entity.Evaluation;

public interface EvaluationService {
    Evaluation evaluate(EvaluationDTO dto);
}