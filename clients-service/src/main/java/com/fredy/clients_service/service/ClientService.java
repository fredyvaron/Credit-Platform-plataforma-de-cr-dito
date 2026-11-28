package com.fredy.clients_service.service;

import com.fredy.clients_service.client.OfficeDirectoryClient;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientSegmentAuditResponse;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientSegment;
import com.fredy.clients_service.entity.ClientSegmentAudit;
import com.fredy.clients_service.repository.ClientRepository;
import com.fredy.clients_service.repository.ClientSegmentAuditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

@Service
public class ClientService {
    private final ClientRepository repository;
    private final ClientSegmentAuditRepository auditRepository;
    private final OfficeDirectoryClient officeDirectory;

    public ClientService(
            ClientRepository repository,
            ClientSegmentAuditRepository auditRepository,
            OfficeDirectoryClient officeDirectory) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.officeDirectory = officeDirectory;
    }

    public List<Client> findAll() { return repository.findAll(); }

    public Client findById(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Cliente no encontrado"));
    }

    public Client create(ClientRequest request) {
        officeDirectory.requireExists(request.officeId());
        Client client = new Client();
        client.setDocumentNumber(request.documentNumber());
        client.setFullName(request.fullName());
        client.setEmail(request.email());
        client.setPhone(request.phone());
        client.setSegment(ClientSegment.STANDARD.name());
        client.setOfficeId(request.officeId());
        return repository.save(client);
    }

    public Client updateContact(Long id, ClientContactRequest request) {
        Client client = findById(id);
        client.setEmail(request.email());
        client.setPhone(request.phone());
        return repository.save(client);
    }

    @Transactional
    public Client updateSegment(Long id, ClientSegmentRequest request, String actor) {
        Client client = findById(id);
        String previous = client.getSegment();
        if (!request.segment().name().equals(previous)) {
            client.setSegment(request.segment().name());
            repository.save(client);
            auditRepository.save(new ClientSegmentAudit(
                    id,
                    previous,
                    request.segment(),
                    actor,
                    request.reason().trim(),
                    Instant.now()));
        }
        return client;
    }

    public List<ClientSegmentAuditResponse> segmentHistory(Long id) {
        findById(id);
        return auditRepository.findAllByClientIdOrderByChangedAtDesc(id).stream()
                .map(ClientSegmentAuditResponse::from)
                .toList();
    }
}
