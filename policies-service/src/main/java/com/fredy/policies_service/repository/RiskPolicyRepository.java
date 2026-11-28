package com.fredy.policies_service.repository;

import com.fredy.policies_service.entity.RiskPolicy;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface RiskPolicyRepository extends JpaRepository<RiskPolicy, Long> {
    @EntityGraph(attributePaths = "approvalRules")
    Optional<RiskPolicy> findFirstByActiveTrueOrderByIdDesc();

    @EntityGraph(attributePaths = "approvalRules")
    List<RiskPolicy> findAllByOrderByIdDesc();
}
