package com.fredy.credits_service.repository;

import com.fredy.credits_service.entity.CreditRequest;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface CreditRequestRepository extends JpaRepository<CreditRequest, Long> {
    @EntityGraph(attributePaths = "installments")
    Optional<CreditRequest> findWithInstallmentsById(Long id);

    List<CreditRequest> findAllByOfficeCode(String officeCode);

    Optional<CreditRequest> findByIdempotencyKey(String idempotencyKey);
}
