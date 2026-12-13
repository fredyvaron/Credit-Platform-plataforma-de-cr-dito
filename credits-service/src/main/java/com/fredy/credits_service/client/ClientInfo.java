package com.fredy.credits_service.client;

import java.time.LocalDate;

public record ClientInfo(
        Long id, String segment, Long officeId, LocalDate birthDate, String clientType, String documentNumber) {
    public static final String LEGAL_ENTITY = "PERSONA_JURIDICA";

    public boolean isLegalEntity() {
        return LEGAL_ENTITY.equals(clientType);
    }
}
