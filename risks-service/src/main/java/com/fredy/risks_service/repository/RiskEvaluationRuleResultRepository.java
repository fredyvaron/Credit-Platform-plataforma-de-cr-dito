package com.fredy.risks_service.repository;

import com.fredy.risks_service.entity.RiskEvaluationRuleResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RiskEvaluationRuleResultRepository extends JpaRepository<RiskEvaluationRuleResult, Long> {
    List<RiskEvaluationRuleResult> findAllByEvaluationIdOrderByPositionAsc(Long evaluationId);
}
