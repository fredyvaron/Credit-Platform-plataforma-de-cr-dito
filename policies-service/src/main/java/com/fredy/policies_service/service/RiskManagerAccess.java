package com.fredy.policies_service.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class RiskManagerAccess {
    private RiskManagerAccess() {
    }

    static void require(String role) {
        if (!"GERENTE_RIESGO".equals(role)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "Solo GERENTE_RIESGO puede modificar este dato");
        }
    }
}
