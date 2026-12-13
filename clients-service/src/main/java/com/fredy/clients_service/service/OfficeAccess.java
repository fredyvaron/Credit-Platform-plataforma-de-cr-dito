package com.fredy.clients_service.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;
import java.util.Set;

/** Alcance por oficina: los roles nacionales ven todas; el resto, solo la suya. */
public final class OfficeAccess {
    private static final Set<String> ALL_OFFICES_ROLES = Set.of(
            "GERENTE_RIESGO",
            "ANALISTA_RIESGOS",
            "ANALISTA_CREDITO",
            "OFICIAL_CUMPLIMIENTO",
            "AUDITOR");

    private OfficeAccess() {
    }

    public static boolean seesAllOffices(String role) {
        return role != null && ALL_OFFICES_ROLES.contains(role);
    }

    /** Oficina a la que se limita la consulta, o null si el rol ve todas. */
    public static Long scopedOfficeId(String role, Long officeId) {
        if (seesAllOffices(role)) {
            return null;
        }
        if (officeId == null) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "El usuario no tiene una oficina asignada");
        }
        return officeId;
    }

    public static void requireAccess(Long clientOfficeId, String role, Long officeId) {
        Long scope = scopedOfficeId(role, officeId);
        if (scope != null && !Objects.equals(clientOfficeId, scope)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "El cliente pertenece a otra oficina");
        }
    }
}
