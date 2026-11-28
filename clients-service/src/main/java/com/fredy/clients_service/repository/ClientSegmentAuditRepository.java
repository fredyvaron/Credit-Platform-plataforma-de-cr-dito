package com.fredy.clients_service.repository;

import com.fredy.clients_service.entity.ClientSegmentAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClientSegmentAuditRepository extends JpaRepository<ClientSegmentAudit, Long> {
    List<ClientSegmentAudit> findAllByClientIdOrderByChangedAtDesc(Long clientId);
}
