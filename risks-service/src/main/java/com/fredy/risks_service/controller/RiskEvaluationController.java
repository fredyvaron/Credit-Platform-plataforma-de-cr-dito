package com.fredy.risks_service.controller;

import com.fredy.risks_service.dto.EvaluateRiskRequest;
import com.fredy.risks_service.dto.RiskEvaluationRequest;
import com.fredy.risks_service.dto.RiskEvaluationResponse;
import com.fredy.risks_service.service.RiskEvaluationService;
import jakarta.validation.Valid;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/risks")
public class RiskEvaluationController {
    private final RiskEvaluationService service;

    public RiskEvaluationController(RiskEvaluationService service) { this.service = service; }

    @GetMapping
    public List<RiskEvaluationResponse> getAll() {
        return service.findAll();
    }

    @PostMapping
    public RiskEvaluationResponse register(@Valid @RequestBody RiskEvaluationRequest request) {
        return service.register(request);
    }

    @PostMapping("/evaluate")
    public RiskEvaluationResponse evaluate(@Valid @RequestBody EvaluateRiskRequest request) {
        return service.evaluate(request);
    }
}
