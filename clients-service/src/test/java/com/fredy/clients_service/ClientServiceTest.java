package com.fredy.clients_service;

import com.fredy.clients_service.client.OfficeDirectoryClient;
import com.fredy.clients_service.dto.ClientRequest;
import com.fredy.clients_service.dto.ClientContactRequest;
import com.fredy.clients_service.dto.ClientSegmentRequest;
import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientSegment;
import com.fredy.clients_service.entity.ClientSegmentAudit;
import com.fredy.clients_service.repository.ClientRepository;
import com.fredy.clients_service.repository.ClientSegmentAuditRepository;
import com.fredy.clients_service.service.ClientService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentCaptor.forClass;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ClientServiceTest {
    private ClientRepository clients;
    private ClientSegmentAuditRepository audits;
    private OfficeDirectoryClient offices;
    private ClientService service;

    @BeforeEach
    void setUp() {
        clients = mock(ClientRepository.class);
        audits = mock(ClientSegmentAuditRepository.class);
        offices = mock(OfficeDirectoryClient.class);
        service = new ClientService(clients, audits, offices);
    }

    @Test
    void newClientsAlwaysStartInStandard() {
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        ClientRequest request = new ClientRequest(
                "DOC-1", "Cliente", null, null, 1L);

        Client created = service.create(request);

        assertEquals("STANDARD", created.getSegment());
    }

    @Test
    void segmentChangePersistsAnAuditWithServerActorAndReason() {
        Client client = new Client();
        client.setId(7L);
        client.setSegment(ClientSegment.STANDARD.name());
        when(clients.findById(7L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(audits.save(any(ClientSegmentAudit.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        Client updated = service.updateSegment(
                7L,
                new ClientSegmentRequest(ClientSegment.VIP, "  Validación de perfil  "),
                "risk.manager");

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
                new ClientContactRequest("nuevo@example.com", "3005551234"));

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
        client.setSegment(ClientSegment.STANDARD.name());
        when(clients.findById(7L)).thenReturn(Optional.of(client));

        service.updateSegment(
                7L,
                new ClientSegmentRequest(ClientSegment.STANDARD, "No se modifica"),
                "risk.manager");

        verify(audits, never()).save(any(ClientSegmentAudit.class));
    }

    @Test
    void changingLegacySegmentKeepsItsOriginalValueInAudit() {
        Client client = new Client();
        client.setId(8L);
        client.setSegment("PYME");
        when(clients.findById(8L)).thenReturn(Optional.of(client));
        when(clients.save(any(Client.class))).thenAnswer(invocation -> invocation.getArgument(0));
        when(audits.save(any(ClientSegmentAudit.class)))
                .thenAnswer(invocation -> invocation.getArgument(0));

        service.updateSegment(
                8L,
                new ClientSegmentRequest(ClientSegment.STANDARD, "Normalización revisada"),
                "risk.manager");

        org.mockito.ArgumentCaptor<ClientSegmentAudit> auditCaptor = forClass(ClientSegmentAudit.class);
        verify(audits).save(auditCaptor.capture());
        assertEquals("PYME", auditCaptor.getValue().getPreviousSegment());
    }
}
