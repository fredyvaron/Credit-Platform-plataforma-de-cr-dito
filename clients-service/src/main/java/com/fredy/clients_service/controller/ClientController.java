package com.fredy.clients_service.controller;

import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientSegmentAuditResponse;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.dto.ClientResponse;
import com.fredy.clients_service.service.ClientService;
import jakarta.validation.Valid;
import org.springframework.security.core.Authentication;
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
    public List<ClientResponse> getAll() {
        return service.findAll().stream().map(ClientResponse::from).toList();
    }

    @GetMapping("/{id}")
    public ClientResponse getById(@PathVariable Long id) {
        return ClientResponse.from(service.findById(id));
    }

    @PostMapping
    public ClientResponse create(@Valid @RequestBody ClientRequest request) {
        return ClientResponse.from(service.create(request));
    }

    @PutMapping("/{id}/contact")
    public ClientResponse updateContact(
            @PathVariable Long id,
            @Valid @RequestBody ClientContactRequest request) {
        return ClientResponse.from(service.updateContact(id, request));
    }

    @PatchMapping("/{id}/segment")
    public ClientResponse updateSegment(
            @PathVariable Long id,
            @Valid @RequestBody ClientSegmentRequest request,
            Authentication authentication) {
        return ClientResponse.from(service.updateSegment(id, request, authentication.getName()));
    }

    @GetMapping("/{id}/segment/audit")
    public List<ClientSegmentAuditResponse> segmentHistory(@PathVariable Long id) {
        return service.segmentHistory(id);
    }
}
