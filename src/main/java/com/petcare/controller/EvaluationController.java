package com.petcare.controller;

import com.petcare.common.Result;
import com.petcare.dto.EvaluationDTO;
import com.petcare.entity.Evaluation;
import com.petcare.service.EvaluationService;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/evaluation")
public class EvaluationController {

    private final EvaluationService evaluationService;

    public EvaluationController(EvaluationService evaluationService) {
        this.evaluationService = evaluationService;
    }

    @PostMapping
    public Result<Evaluation> evaluate(@RequestBody EvaluationDTO dto) {
        return Result.success(evaluationService.evaluate(dto));
    }
}