package com.fredy.risks_service.client.bureau;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.time.Instant;
import java.util.Locale;

/**
 * Buró simulado y determinista: el mismo documento produce siempre el mismo puntaje.
 * Cerca del 5 % de los documentos quedan "sin historial" (puntaje 0); el resto, entre 150 y 999.
 * Solo para desarrollo y beta: BureauConfig impide usarlo con el perfil de producción.
 */
public class SimulatedBureauClient implements BureauClient {
    private final Clock clock;

    public SimulatedBureauClient(Clock clock) {
        this.clock = clock;
    }

    @Override
    public BureauReport fetch(String documentNumber) {
        String normalized = normalize(documentNumber);
        long value = unsignedPrefix(sha256(normalized));
        int score = value % 20 == 0 ? 0 : 150 + (int) (value % 850);
        return new BureauReport(score, BureauReport.SIMULATED, Instant.now(clock));
    }

    private static String normalize(String documentNumber) {
        if (documentNumber == null || documentNumber.isBlank()) {
            throw new IllegalArgumentException("El documento es obligatorio para consultar el buró");
        }
        return documentNumber.replaceAll("[\\s.\\-]", "").toUpperCase(Locale.ROOT);
    }

    private static byte[] sha256(String value) {
        try {
            return MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 no disponible", exception);
        }
    }

    private static long unsignedPrefix(byte[] digest) {
        return ((digest[0] & 0xFFL) << 24) | ((digest[1] & 0xFFL) << 16)
                | ((digest[2] & 0xFFL) << 8) | (digest[3] & 0xFFL);
    }
}
