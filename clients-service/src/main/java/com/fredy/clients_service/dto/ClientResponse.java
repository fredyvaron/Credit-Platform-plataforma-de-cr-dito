package com.fredy.clients_service.dto;

import com.fredy.clients_service.entity.Client;
import com.fredy.clients_service.entity.ClientType;

import java.time.LocalDate;

public record ClientResponse(
        Long id,
        String documentNumber,
        String fullName,
        String email,
        String phone,
        String segment,
        Long officeId,
        LocalDate birthDate,
        ClientType clientType) {

    public static ClientResponse from(Client client) {
        return new ClientResponse(
                client.getId(),
                client.getDocumentNumber(),
                client.getFullName(),
                client.getEmail(),
                client.getPhone(),
                client.getSegment(),
                client.getOfficeId(),
                client.getBirthDate(),
                client.getClientType());
    }
}
