package com.fredy.risks_service.repository;

import com.fredy.risks_service.entity.RiskEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface RiskEvaluationRepository extends JpaRepository<RiskEvaluation, Long> {
    Optional<RiskEvaluation> findByEvaluationKey(String evaluationKey);

    Optional<RiskEvaluation> findFirstByCreditRequestIdAndEvaluationKeyIsNotNullOrderByIdDesc(Long creditRequestId);
}
