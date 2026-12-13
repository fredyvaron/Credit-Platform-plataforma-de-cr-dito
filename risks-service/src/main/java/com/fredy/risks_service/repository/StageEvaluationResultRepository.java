package com.fredy.risks_service.repository;

import com.fredy.risks_service.entity.StageEvaluationResult;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Collection;
import java.util.List;

public interface StageEvaluationResultRepository extends JpaRepository<StageEvaluationResult, Long> {
    List<StageEvaluationResult> findAllByStageEvaluationIdInOrderByStageEvaluationIdAscPositionAsc(
            Collection<Long> stageEvaluationIds);
}
