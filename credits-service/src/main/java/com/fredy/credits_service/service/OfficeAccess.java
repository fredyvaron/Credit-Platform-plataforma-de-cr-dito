package com.fredy.credits_service.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.util.Objects;
import java.util.Set;

/** Alcance de lectura por oficina: los roles nacionales ven todas; el resto, solo la suya. */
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
    public static String scopedOffice(String role, String officeCode) {
        if (seesAllOffices(role)) {
            return null;
        }
        if (officeCode == null || officeCode.isBlank()) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "El usuario no tiene una oficina asignada");
        }
        return officeCode;
    }

    public static void requireAccess(String creditOfficeCode, String role, String officeCode) {
        String scope = scopedOffice(role, officeCode);
        if (scope != null && !Objects.equals(creditOfficeCode, scope)) {
            throw new ResponseStatusException(
                    HttpStatus.FORBIDDEN, "La solicitud pertenece a otra oficina");
        }
    }
}
