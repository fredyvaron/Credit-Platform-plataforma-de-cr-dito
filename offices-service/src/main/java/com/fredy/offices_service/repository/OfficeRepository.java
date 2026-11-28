package com.fredy.offices_service.repository;

import com.fredy.offices_service.entity.Office;
import org.springframework.data.jpa.repository.JpaRepository;

public interface OfficeRepository extends JpaRepository<Office, Long> {
    boolean existsByCode(String code);
}
