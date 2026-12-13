package com.fredy.risks_service.repository;

import com.fredy.risks_service.entity.StageEvaluation;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface StageEvaluationRepository extends JpaRepository<StageEvaluation, Long> {
    List<StageEvaluation> findAllByCreditRequestIdOrderByIdDesc(Long creditRequestId);
}
