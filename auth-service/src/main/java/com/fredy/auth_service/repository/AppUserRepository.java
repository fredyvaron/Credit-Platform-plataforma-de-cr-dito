package com.fredy.auth_service.repository;

import com.fredy.auth_service.entity.AppUser;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface AppUserRepository extends JpaRepository<AppUser, Long> {
    Optional<AppUser> findByUsername(String username);

    Optional<AppUser> findByEmployeeId(Long employeeId);

    boolean existsByUsername(String username);

    boolean existsByRole(String role);
}
