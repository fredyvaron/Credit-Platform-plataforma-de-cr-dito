package com.fredy.clients_service.repository;

import com.fredy.clients_service.entity.ClientIdentityAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClientIdentityAuditRepository extends JpaRepository<ClientIdentityAudit, Long> {
    List<ClientIdentityAudit> findAllByClientIdOrderByChangedAtDescIdDesc(Long clientId);
}
