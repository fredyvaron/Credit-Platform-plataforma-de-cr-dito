package com.fredy.risks_service.client.bureau;

import java.time.Instant;

/**
 * Resultado de una consulta a buró. score va de 0 a 999; 0 significa sin historial crediticio.
 * source identifica el origen (SIMULATED mientras no exista un proveedor real).
 */
public record BureauReport(int score, String source, Instant consultedAt) {
    public static final String SIMULATED = "SIMULATED";

    public boolean hasHistory() {
        return score > 0;
    }
}
