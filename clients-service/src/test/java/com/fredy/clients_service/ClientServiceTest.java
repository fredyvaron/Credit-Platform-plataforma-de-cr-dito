package com.fredy.clients_service;

import com.fredy.clients_service.client.OfficeDirectoryClient;
import com.fredy.clients_service.dto.ClientBirthDateRequest;
import com.fredy.clients_service.dto.ClientIdentityRequest;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientIdentityAudit;
import com.fredy.clients_service.entity.ClientSegment;
import com.fredy.clients_service.entity.ClientType;
import com.fredy.clients_service.entity.ClientSegmentAudit;
import com.fredy.clients_service.repository.ClientIdentityAuditRepository;
import com.fredy.clients_service.repository.ClientRepository;
import com.fredy.clients_service.repository.ClientSegmentAuditRepository;
import com.fredy.clients_service.service.ClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.LocalDate;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClientServiceTest {
    private static final String NATIONAL_ROLE = "GERENTE_RIESGO";
    private static final String BRANCH_ROLE = "ASESOR_COMERCIAL";

    private ClientRepository clients;
    private ClientSegmentAuditRepository audits;
    private ClientIdentityAuditRepository identityAudits;
    private com.fredy.clients_service.repository.ClientOfficeAuditRepository officeAudits;
    private OfficeDirectoryClient offices;
    private ClientService service;

    @BeforeEach
    void setUp() {
        clients = mock(ClientRepository.class);
        audits = mock(ClientSegmentAuditRepository.class);
        offices = mock(OfficeDirectoryClient.class);
        identityAudits = mock(ClientIdentityAuditRepository.class);
        officeAudits = mock(com.fredy.clients_service.repository.ClientOfficeAuditRepository.class);
        service = new ClientService(clients, audits, identityAudits, officeAudits, offices);
    }

    @Test
    void newClientsAlwaysStartInStandard() {
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ClientRequest request = new ClientRequest(
                "DOC-1", "Cliente", null, null, 1L, LocalDate.of(1990, 5, 17), ClientType.PERSONA_NATURAL);

        Client created = service.create(request, NATIONAL_ROLE, null);

        assertEquals("STANDARD", created.getSegment());
        assertEquals(LocalDate.of(1990, 5, 17), created.getBirthDate());
    }

    @Test
    void rejectsBirthDateBefore1900() {
        ClientRequest request = new ClientRequest(
                "DOC-1", "Cliente", null, null, 1L, LocalDate.of(1899, 12, 31), ClientType.PERSONA_NATURAL);

        assertThrows(IllegalArgumentException.class,
                () -> service.create(request, NATIONAL_ROLE, null));
        verify(clients, never()).save(any(Client.class));
    }

    @Test
    void legalEntitiesAreCreatedWithoutBirthDateAndNaturalPersonsRequireIt() {
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Client company = service.create(new ClientRequest(
                "900123456", "Empresa S.A.S.", null, null, 1L, null, ClientType.PERSONA_JURIDICA),
                NATIONAL_ROLE, null);
        assertEquals(ClientType.PERSONA_JURIDICA, company.getClientType());
        assertEquals(null, company.getBirthDate());

        assertThrows(IllegalArgumentException.class, () -> service.create(new ClientRequest(
                "900123457", "Empresa", null, null, 1L, LocalDate.of(2000, 1, 1), ClientType.PERSONA_JURIDICA),
                NATIONAL_ROLE, null));
        assertThrows(IllegalArgumentException.class, () -> service.create(new ClientRequest(
                "DOC-2", "Persona", null, null, 1L, null, ClientType.PERSONA_NATURAL),
                NATIONAL_ROLE, null));
    }

    @Test
    void riskManagerCorrectsIdentityWithAudit() {
        Client client = new Client();
        client.setId(7L);
        client.setOfficeId(1L);
        client.setBirthDate(LocalDate.of(2010, 1, 2));
        when(clients.findById(7L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Client updated = service.correctIdentity(7L, new ClientIdentityRequest(
                ClientType.PERSONA_NATURAL, LocalDate.of(1985, 1, 2), "  Error de digitación  "),
                "gerente", NATIONAL_ROLE, null);

        assertEquals(LocalDate.of(1985, 1, 2), updated.getBirthDate());
        org.mockito.ArgumentCaptor<ClientIdentityAudit> audit = forClass(ClientIdentityAudit.class);
        verify(identityAudits).save(audit.capture());
        assertEquals("clientType=PERSONA_NATURAL;birthDate=2010-01-02", audit.getValue().getPreviousValue());
        assertEquals("clientType=PERSONA_NATURAL;birthDate=1985-01-02", audit.getValue().getNewValue());
        assertEquals("gerente", audit.getValue().getChangedBy());
        assertEquals("Error de digitación", audit.getValue().getReason());

        assertThrows(IllegalArgumentException.class, () -> service.correctIdentity(7L, new ClientIdentityRequest(
                ClientType.PERSONA_NATURAL, LocalDate.of(1985, 1, 2), "Sin cambios"), "gerente", NATIONAL_ROLE, null));
    }

    @Test
    void registersBirthDateOnlyWhenMissing() {
        Client client = new Client();
        client.setId(7L);
        client.setOfficeId(1L);
        when(clients.findById(7L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Client updated = service.registerBirthDate(
                7L, new ClientBirthDateRequest(LocalDate.of(1985, 1, 2)), NATIONAL_ROLE, null);
        assertEquals(LocalDate.of(1985, 1, 2), updated.getBirthDate());

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.registerBirthDate(
                        7L, new ClientBirthDateRequest(LocalDate.of(2010, 1, 2)), NATIONAL_ROLE, null));
        assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
        assertEquals(LocalDate.of(1985, 1, 2), client.getBirthDate());
    }

    @Test
    void segmentChangePersistsAnAuditWithServerActorAndReason() {
        Client client = new Client();
        client.setId(7L);
        client.setOfficeId(1L);
        client.setSegment(ClientSegment.STANDARD.name());
        when(clients.findById(7L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(audits.save(any(ClientSegmentAudit.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Client updated = service.updateSegment(
                7L,
                new ClientSegmentRequest(ClientSegment.VIP, "  Validación de perfil  "),
                "risk.manager", NATIONAL_ROLE, null);

        assertEquals("VIP", updated.getSegment());
        org.mockito.ArgumentCaptor<ClientSegmentAudit> auditCaptor = forClass(ClientSegmentAudit.class);
        verify(audits).save(auditCaptor.capture());
        assertEquals("STANDARD", auditCaptor.getValue().getPreviousSegment());
        assertEquals(ClientSegment.VIP, auditCaptor.getValue().getNewSegment());
        assertEquals("risk.manager", auditCaptor.getValue().getChangedBy());
        assertEquals("Validación de perfil", auditCaptor.getValue().getReason());
    }

    @Test
    void contactUpdateCannotChangeNameOfficeOrSegment() {
        Client client = new Client();
        client.setId(9L);
        client.setFullName("Nombre Original");
        client.setOfficeId(2L);
        client.setSegment("VIP");
        when(clients.findById(9L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Client updated = service.updateContact(
                9L,
                new ClientContactRequest("nuevo@example.com", "3005551234"),
                NATIONAL_ROLE, null);

        assertEquals("nuevo@example.com", updated.getEmail());
        assertEquals("3005551234", updated.getPhone());
        assertEquals("Nombre Original", updated.getFullName());
        assertEquals(2L, updated.getOfficeId());
        assertEquals("VIP", updated.getSegment());
    }

    @Test
    void selectingTheExistingSegmentDoesNotCreateAnAuditRecord() {
        Client client = new Client();
        client.setId(7L);
        client.setOfficeId(1L);
        client.setSegment(ClientSegment.STANDARD.name());
        when(clients.findById(7L)).thenReturn(Optional.of(client));

        service.updateSegment(
                7L,
                new ClientSegmentRequest(ClientSegment.STANDARD, "No se modifica"),
                "risk.manager", NATIONAL_ROLE, null);

        verify(audits, never()).save(any(ClientSegmentAudit.class));
    }

    @Test
    void changingLegacySegmentKeepsItsOriginalValueInAudit() {
        Client client = new Client();
        client.setId(8L);
        client.setOfficeId(1L);
        client.setSegment("PYME");
        when(clients.findById(8L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(audits.save(any(ClientSegmentAudit.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.updateSegment(
                8L,
                new ClientSegmentRequest(ClientSegment.STANDARD, "Normalización revisada"),
                "risk.manager", NATIONAL_ROLE, null);

        org.mockito.ArgumentCaptor<ClientSegmentAudit> auditCaptor = forClass(ClientSegmentAudit.class);
        verify(audits).save(auditCaptor.capture());
        assertEquals("PYME", auditCaptor.getValue().getPreviousSegment());
    }

    @Test
    void identityReviewCandidatesAreNaturalPersonsWithoutBirthDate() {
        Client candidate = new Client();
        when(clients.findAllByClientTypeAndBirthDateIsNullOrderByIdAsc(
                com.fredy.clients_service.entity.ClientType.PERSONA_NATURAL)).thenReturn(java.util.List.of(candidate));

        assertEquals(java.util.List.of(candidate),
                service.identityReviewCandidates(NATIONAL_ROLE, null));
    }

    @Test
    void riskManagerMovesClientToAnotherOfficeWithAudit() {
        Client client = new Client();
        client.setId(5L);
        client.setOfficeId(1L);
        when(clients.findById(5L)).thenReturn(java.util.Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));

        Client moved = service.changeOffice(5L,
                new com.fredy.clients_service.dto.ClientOfficeRequest(2L, "  Cambio de residencia  "),
                "riesgo", NATIONAL_ROLE, null);

        assertEquals(2L, moved.getOfficeId());
        verify(offices).requireExists(2L);
        var audit = forClass(com.fredy.clients_service.entity.ClientOfficeAudit.class);
        verify(officeAudits).save(audit.capture());
        assertEquals(1L, audit.getValue().getPreviousOfficeId());
        assertEquals(2L, audit.getValue().getNewOfficeId());
        assertEquals("riesgo", audit.getValue().getChangedBy());
        assertEquals("Cambio de residencia", audit.getValue().getReason());
    }

    @Test
    void movingClientToSameOfficeIsRejectedWithoutAudit() {
        Client client = new Client();
        client.setId(5L);
        client.setOfficeId(1L);
        when(clients.findById(5L)).thenReturn(java.util.Optional.of(client));

        assertThrows(IllegalArgumentException.class, () -> service.changeOffice(5L,
                new com.fredy.clients_service.dto.ClientOfficeRequest(1L, "Sin cambio"),
                "riesgo", NATIONAL_ROLE, null));
        verify(officeAudits, never()).save(any());
    }

    @Test
    void branchUserListsOnlyClientsOfOwnOffice() {
        Client own = new Client();
        when(clients.findAllByOfficeIdOrderByIdAsc(2L)).thenReturn(java.util.List.of(own));

        assertEquals(java.util.List.of(own), service.findAll(BRANCH_ROLE, 2L));
        verify(clients, never()).findAll();
    }

    @Test
    void branchUserWithoutOfficeCannotList() {
        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.findAll(BRANCH_ROLE, null));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(clients, never()).findAll();
    }

    @Test
    void branchUserCannotReadClientOfAnotherOffice() {
        Client other = new Client();
        other.setId(3L);
        other.setOfficeId(2L);
        when(clients.findById(3L)).thenReturn(Optional.of(other));

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.findById(3L, BRANCH_ROLE, 1L));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
    }

    @Test
    void branchUserCannotCreateClientForAnotherOffice() {
        ClientRequest request = new ClientRequest(
                "DOC-3", "Cliente", null, null, 2L, LocalDate.of(1990, 5, 17), ClientType.PERSONA_NATURAL);

        ResponseStatusException exception = assertThrows(ResponseStatusException.class,
                () -> service.create(request, BRANCH_ROLE, 1L));
        assertEquals(HttpStatus.FORBIDDEN, exception.getStatusCode());
        verify(clients, never()).save(any(Client.class));
    }

    @Test
    void branchUserCreatesClientForOwnOffice() {
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ClientRequest request = new ClientRequest(
                "DOC-4", "Cliente", null, null, 1L, LocalDate.of(1990, 5, 17), ClientType.PERSONA_NATURAL);

        Client created = service.create(request, BRANCH_ROLE, 1L);

        assertEquals(1L, created.getOfficeId());
        verify(offices).requireExists(1L);
    }
}
