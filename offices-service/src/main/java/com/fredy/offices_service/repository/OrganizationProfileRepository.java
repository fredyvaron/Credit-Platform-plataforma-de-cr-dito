package com.fredy.offices_service.repository;

import com.fredy.offices_service.entity.OrganizationProfile;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface OrganizationProfileRepository extends JpaRepository<OrganizationProfile, Long> {
    Optional<OrganizationProfile> findTopByOrderByIdAsc();
}
