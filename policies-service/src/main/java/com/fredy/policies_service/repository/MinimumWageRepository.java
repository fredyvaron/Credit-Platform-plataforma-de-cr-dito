package com.fredy.policies_service.repository;

import com.fredy.policies_service.entity.MinimumWage;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface MinimumWageRepository extends JpaRepository<MinimumWage, Long> {
    List<MinimumWage> findAllByOrderByValidYearDesc();
    Optional<MinimumWage> findByValidYear(Integer validYear);
}
