package com.fredy.credits_service.repository;

import com.fredy.credits_service.entity.CreditDocument;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface CreditDocumentRepository extends JpaRepository<CreditDocument, UUID> {
    List<CreditDocument> findAllByCreditIdOrderByUploadedAtDesc(Long creditId);
    Optional<CreditDocument> findByIdAndCreditId(UUID id, Long creditId);
    long countByCreditIdAndType(Long creditId, com.fredy.credits_service.entity.CreditDocumentType type);
}
