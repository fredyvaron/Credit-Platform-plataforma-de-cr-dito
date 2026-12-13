package com.fredy.clients_service.service;

import com.fredy.clients_service.client.OfficeDirectoryClient;
import com.fredy.clients_service.dto.ClientBirthDateRequest;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientIdentityRequest;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientSegmentAuditResponse;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientIdentityAudit;
import com.fredy.clients_service.entity.ClientSegment;
import com.fredy.clients_service.entity.ClientType;
import com.fredy.clients_service.entity.ClientOfficeAudit;
import com.fredy.clients_service.dto.ClientOfficeRequest;
import com.fredy.clients_service.repository.ClientOfficeAuditRepository;
import com.fredy.clients_service.entity.ClientSegmentAudit;
import com.fredy.clients_service.repository.ClientIdentityAuditRepository;
import com.fredy.clients_service.repository.ClientRepository;
import com.fredy.clients_service.repository.ClientSegmentAuditRepository;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Objects;

@Service
public class ClientService {
    private final ClientRepository repository;
    private final ClientSegmentAuditRepository auditRepository;
    private final ClientIdentityAuditRepository identityAuditRepository;
    private final ClientOfficeAuditRepository officeAuditRepository;
    private final OfficeDirectoryClient officeDirectory;

    public ClientService(
            ClientRepository repository,
            ClientSegmentAuditRepository auditRepository,
            ClientIdentityAuditRepository identityAuditRepository,
            ClientOfficeAuditRepository officeAuditRepository,
            OfficeDirectoryClient officeDirectory) {
        this.repository = repository;
        this.auditRepository = auditRepository;
        this.identityAuditRepository = identityAuditRepository;
        this.officeDirectory = officeDirectory;
        this.officeAuditRepository = officeAuditRepository;
    }

    public List<Client> findAll(String role, Long officeId) {
        Long scope = OfficeAccess.scopedOfficeId(role, officeId);
        return scope == null ? repository.findAll() : repository.findAllByOfficeIdOrderByIdAsc(scope);
    }

    public List<Client> identityReviewCandidates(String role, Long officeId) {
        Long scope = OfficeAccess.scopedOfficeId(role, officeId);
        return scope == null
                ? repository.findAllByClientTypeAndBirthDateIsNullOrderByIdAsc(ClientType.PERSONA_NATURAL)
                : repository.findAllByClientTypeAndBirthDateIsNullAndOfficeIdOrderByIdAsc(
                        ClientType.PERSONA_NATURAL, scope);
    }

    public Client findById(Long id, String role, Long officeId) {
        Client client = requireClient(id);
        OfficeAccess.requireAccess(client.getOfficeId(), role, officeId);
        return client;
    }

    public Client create(ClientRequest request, String role, Long officeId) {
        Long scope = OfficeAccess.scopedOfficeId(role, officeId);
        if (scope != null && !Objects.equals(request.officeId(), scope)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Solo puede crear clientes de su oficina");
        }
        officeDirectory.requireExists(request.officeId());
        Client client = new Client();
        client.setDocumentNumber(request.documentNumber());
        client.setFullName(request.fullName());
        client.setEmail(request.email());
        client.setPhone(request.phone());
        client.setSegment(ClientSegment.STANDARD.name());
        client.setOfficeId(request.officeId());
        client.setClientType(request.clientType());
        client.setBirthDate(birthDateFor(request.clientType(), request.birthDate()));
        return repository.save(client);
    }

    public Client registerBirthDate(
            Long id, ClientBirthDateRequest request, String role, Long officeId) {
        Client client = findById(id, role, officeId);
        if (client.getClientType() == ClientType.PERSONA_JURIDICA) {
            throw new IllegalArgumentException("Una persona jurídica no tiene fecha de nacimiento");
        }
        if (client.getBirthDate() != null) {
            throw new ResponseStatusException(
                    HttpStatus.CONFLICT, "El cliente ya tiene fecha de nacimiento registrada");
        }
        client.setBirthDate(validBirthDate(request.birthDate()));
        return repository.save(client);
    }

    /** Las solicitudes ya creadas conservan su oficina; las nuevas usan la oficina actual del cliente. */
    @Transactional
    public Client changeOffice(
            Long id, ClientOfficeRequest request, String actor, String role, Long officeId) {
        Client client = findById(id, role, officeId);
        if (Objects.equals(client.getOfficeId(), request.officeId())) {
            throw new IllegalArgumentException("El cliente ya pertenece a esa oficina");
        }
        Long scope = OfficeAccess.scopedOfficeId(role, officeId);
        if (scope != null && !Objects.equals(request.officeId(), scope)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Solo puede mover clientes a su oficina");
        }
        officeDirectory.requireExists(request.officeId());
        Long previous = client.getOfficeId();
        client.setOfficeId(request.officeId());
        Client saved = repository.save(client);
        officeAuditRepository.save(new ClientOfficeAudit(
                saved.getId(), previous, request.officeId(), actor, request.reason().trim(), Instant.now()));
        return saved;
    }

    public List<ClientOfficeAudit> officeHistory(Long id, String role, Long officeId) {
        findById(id, role, officeId);
        return officeAuditRepository.findAllByClientIdOrderByChangedAtDescIdDesc(id);
    }

    @Transactional
    public Client correctIdentity(
            Long id, ClientIdentityRequest request, String actor, String role, Long officeId) {
        Client client = findById(id, role, officeId);
        String previous = describeIdentity(client.getClientType(), client.getBirthDate());
        LocalDate birthDate = birthDateFor(request.clientType(), request.birthDate());
        String next = describeIdentity(request.clientType(), birthDate);
        if (previous.equals(next)) {
            throw new IllegalArgumentException("Los datos de identidad no cambiaron");
        }
        client.setClientType(request.clientType());
        client.setBirthDate(birthDate);
        Client saved = repository.save(client);
        identityAuditRepository.save(new ClientIdentityAudit(
                saved.getId(), previous, next, actor, request.reason().trim(), Instant.now()));
        return saved;
    }

    public List<ClientIdentityAudit> identityHistory(Long id, String role, Long officeId) {
        findById(id, role, officeId);
        return identityAuditRepository.findAllByClientIdOrderByChangedAtDescIdDesc(id);
    }

    /** Persona natural: fecha obligatoria y válida. Persona jurídica: no lleva fecha de nacimiento. */
    private LocalDate birthDateFor(ClientType type, LocalDate birthDate) {
        if (type == ClientType.PERSONA_JURIDICA) {
            if (birthDate != null) {
                throw new IllegalArgumentException("Una persona jurídica no tiene fecha de nacimiento");
            }
            return null;
        }
        if (birthDate == null) {
            throw new IllegalArgumentException("La fecha de nacimiento es obligatoria para personas naturales");
        }
        return validBirthDate(birthDate);
    }

    private static String describeIdentity(ClientType type, LocalDate birthDate) {
        return "clientType=" + type + ";birthDate=" + (birthDate == null ? "" : birthDate);
    }

    private LocalDate validBirthDate(LocalDate birthDate) {
        if (birthDate == null || birthDate.isBefore(LocalDate.of(1900, 1, 1))) {
            throw new IllegalArgumentException("La fecha de nacimiento no es válida");
        }
        return birthDate;
    }

    public Client updateContact(Long id, ClientContactRequest request, String role, Long officeId) {
        Client client = findById(id, role, officeId);
        client.setEmail(request.email());
        client.setPhone(request.phone());
        return repository.save(client);
    }

    @Transactional
    public Client updateSegment(
            Long id, ClientSegmentRequest request, String actor, String role, Long officeId) {
        Client client = findById(id, role, officeId);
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

    public List<ClientSegmentAuditResponse> segmentHistory(Long id, String role, Long officeId) {
        findById(id, role, officeId);
        return auditRepository.findAllByClientIdOrderByChangedAtDesc(id).stream()
                .map(ClientSegmentAuditResponse::from)
                .toList();
    }

    private Client requireClient(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND, "Cliente no encontrado"));
    }
}
