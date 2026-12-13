package com.fredy.policies_service.repository;

import com.fredy.policies_service.entity.ReferenceAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ReferenceAuditRepository extends JpaRepository<ReferenceAuditEvent, Long> {
    List<ReferenceAuditEvent> findByEntityTypeAndEntityKeyOrderByCreatedAtDescIdDesc(
            String entityType, String entityKey);
}
