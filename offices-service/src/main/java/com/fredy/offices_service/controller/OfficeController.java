package com.fredy.offices_service.controller;

import com.fredy.offices_service.dto.OfficeRequest;
import com.fredy.offices_service.dto.OfficeResponse;
import com.fredy.offices_service.dto.OrganizationProfileRequest;
import com.fredy.offices_service.dto.OrganizationProfileResponse;
import com.fredy.offices_service.service.OfficeService;
import com.fredy.offices_service.service.OrganizationProfileService;
import jakarta.validation.Valid;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/offices")
public class OfficeController {
    private final OfficeService service;
    private final OrganizationProfileService organizationService;

    public OfficeController(OfficeService service, OrganizationProfileService organizationService) {
        this.service = service;
        this.organizationService = organizationService;
    }

    @GetMapping
    public List<OfficeResponse> getAll() {
        return service.findAll().stream().map(OfficeResponse::from).toList();
    }

    @GetMapping("/{id}")
    public OfficeResponse getById(@PathVariable Long id) {
        return OfficeResponse.from(service.findById(id));
    }

    @PostMapping
    public OfficeResponse create(@Valid @RequestBody OfficeRequest request) {
        return OfficeResponse.from(service.create(request));
    }

    @PutMapping("/{id}")
    public OfficeResponse update(@PathVariable Long id, @Valid @RequestBody OfficeRequest request) {
        return OfficeResponse.from(service.update(id, request));
    }

    @GetMapping("/organization-profile")
    public OrganizationProfileResponse getProfile() {
        return OrganizationProfileResponse.from(organizationService.findProfile());
    }

    @PutMapping("/organization-profile")
    public OrganizationProfileResponse updateProfile(
            @Valid @RequestBody OrganizationProfileRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return OrganizationProfileResponse.from(
                organizationService.update(request, jwt.getSubject()));
    }
}
