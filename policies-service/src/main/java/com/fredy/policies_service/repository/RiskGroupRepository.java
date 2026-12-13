package com.fredy.policies_service.repository;

import com.fredy.policies_service.entity.RiskGroup;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface RiskGroupRepository extends JpaRepository<RiskGroup, Long> {
    List<RiskGroup> findAllByOrderByCodeAsc();
}
