package com.fredy.clients_service.controller;

import com.fredy.clients_service.dto.ClientBirthDateRequest;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientIdentityAuditResponse;
import com.fredy.clients_service.dto.ClientIdentityRequest;
import com.fredy.clients_service.dto.ClientSegmentAuditResponse;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.dto.ClientResponse;
import com.fredy.clients_service.service.ClientService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/clients")
public class ClientController {
    private final ClientService service;

    public ClientController(ClientService service) {
        this.service = service;
    }

    @GetMapping
    public List<ClientResponse> getAll(@AuthenticationPrincipal Jwt jwt) {
        return service.findAll(role(jwt), officeId(jwt)).stream().map(ClientResponse::from).toList();
    }

    @GetMapping("/identity/review-candidates")
    public List<ClientResponse> identityReviewCandidates(@AuthenticationPrincipal Jwt jwt) {
        return service.identityReviewCandidates(role(jwt), officeId(jwt)).stream()
                .map(ClientResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ClientResponse getById(@PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(service.findById(id, role(jwt), officeId(jwt)));
    }

    @PostMapping
    public ClientResponse create(
            @Valid @RequestBody ClientRequest request, @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(service.create(request, role(jwt), officeId(jwt)));
    }

    @PutMapping("/{id}/contact")
    public ClientResponse updateContact(
            @PathVariable Long id,
            @Valid @RequestBody ClientContactRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(service.updateContact(id, request, role(jwt), officeId(jwt)));
    }

    @PutMapping("/{id}/birth-date")
    public ClientResponse registerBirthDate(
            @PathVariable Long id,
            @Valid @RequestBody ClientBirthDateRequest request,
            @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(
                service.registerBirthDate(id, request, role(jwt), officeId(jwt)));
    }

    @PatchMapping("/{id}/office")
    public ClientResponse changeOffice(
            @PathVariable Long id,
            @Valid @RequestBody com.fredy.clients_service.dto.ClientOfficeRequest request,
            Authentication authentication,
            @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(service.changeOffice(
                id, request, authentication.getName(), role(jwt), officeId(jwt)));
    }

    @GetMapping("/{id}/office/audit")
    public List<com.fredy.clients_service.dto.ClientOfficeAuditResponse> officeHistory(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.officeHistory(id, role(jwt), officeId(jwt)).stream()
                .map(com.fredy.clients_service.dto.ClientOfficeAuditResponse::from).toList();
    }

    @PatchMapping("/{id}/identity")
    public ClientResponse correctIdentity(
            @PathVariable Long id,
            @Valid @RequestBody ClientIdentityRequest request,
            Authentication authentication,
            @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(service.correctIdentity(
                id, request, authentication.getName(), role(jwt), officeId(jwt)));
    }

    @GetMapping("/{id}/identity/audit")
    public List<ClientIdentityAuditResponse> identityHistory(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.identityHistory(id, role(jwt), officeId(jwt)).stream()
                .map(ClientIdentityAuditResponse::from).toList();
    }

    @PatchMapping("/{id}/segment")
    public ClientResponse updateSegment(
            @PathVariable Long id,
            @Valid @RequestBody ClientSegmentRequest request,
            Authentication authentication,
            @AuthenticationPrincipal Jwt jwt) {
        return ClientResponse.from(service.updateSegment(
                id, request, authentication.getName(), role(jwt), officeId(jwt)));
    }

    @GetMapping("/{id}/segment/audit")
    public List<ClientSegmentAuditResponse> segmentHistory(
            @PathVariable Long id, @AuthenticationPrincipal Jwt jwt) {
        return service.segmentHistory(id, role(jwt), officeId(jwt));
    }

    private static String role(Jwt jwt) {
        return jwt.getClaimAsString("role");
    }

    private static Long officeId(Jwt jwt) {
        Object claim = jwt.getClaim("officeId");
        return claim instanceof Number number ? number.longValue() : null;
    }
}
