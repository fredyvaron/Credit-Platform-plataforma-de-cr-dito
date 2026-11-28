package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.Client;

public record ClientResponse(
        Long id,
        String documentNumber,
        String fullName,
        String email,
        String phone,
        String segment,
        Long officeId) {

    public static ClientResponse from(Client client) {
        return new ClientResponse(
                client.getId(),
                client.getDocumentNumber(),
                client.getFullName(),
                client.getEmail(),
                client.getPhone(),
                client.getSegment(),
                client.getOfficeId());
    }
}
