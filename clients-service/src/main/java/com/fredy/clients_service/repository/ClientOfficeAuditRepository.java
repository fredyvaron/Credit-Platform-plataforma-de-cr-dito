package com.fredy.clients_service.repository;

import com.fredy.clients_service.entity.ClientOfficeAudit;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface ClientOfficeAuditRepository extends JpaRepository<ClientOfficeAudit, Long> {
    List<ClientOfficeAudit> findAllByClientIdOrderByChangedAtDescIdDesc(Long clientId);
}
