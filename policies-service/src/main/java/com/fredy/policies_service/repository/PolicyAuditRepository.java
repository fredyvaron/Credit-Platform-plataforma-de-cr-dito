package com.fredy.policies_service.repository;

import com.fredy.policies_service.entity.PolicyAuditEvent;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PolicyAuditRepository extends JpaRepository<PolicyAuditEvent, Long> {
    List<PolicyAuditEvent> findByPolicyIdOrderByCreatedAtAscIdAsc(Long policyId);

    List<PolicyAuditEvent> findAllByOrderByCreatedAtAscIdAsc();
}
