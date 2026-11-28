package com.fredy.credits_service.service;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

@Service
public class BankAccountEncryptionService {
    private static final int NONCE_SIZE = 12;
    private static final int TAG_SIZE_BITS = 128;
    private final String configuredKey;
    private final SecureRandom secureRandom = new SecureRandom();

    public BankAccountEncryptionService(
            @Value("${app.encryption.data-key:}") String configuredKey) {
        this.configuredKey = configuredKey;
        if (!configuredKey.isEmpty() && !configuredKey.matches("[0-9a-fA-F]{64}")) {
            throw new IllegalStateException(
                    "CREDITS_DATA_ENCRYPTION_KEY debe contener 64 caracteres hexadecimales");
        }
    }

    public String encrypt(String accountNumber) {
        if (configuredKey.length() != 64) {
            throw new ResponseStatusException(
                    HttpStatus.INTERNAL_SERVER_ERROR,
                    "CREDITS_DATA_ENCRYPTION_KEY debe configurarse como 64 caracteres hexadecimales");
        }
        try {
            byte[] nonce = new byte[NONCE_SIZE];
            secureRandom.nextBytes(nonce);
            Cipher cipher = Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(
                    Cipher.ENCRYPT_MODE,
                    new SecretKeySpec(HexFormat.of().parseHex(configuredKey), "AES"),
                    new GCMParameterSpec(TAG_SIZE_BITS, nonce));
            byte[] encrypted = cipher.doFinal(accountNumber.getBytes(StandardCharsets.UTF_8));
            return Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(nonce.length + encrypted.length)
                            .put(nonce)
                            .put(encrypted)
                            .array());
        } catch (GeneralSecurityException | IllegalArgumentException exception) {
            throw new IllegalStateException("No fue posible proteger el número de cuenta", exception);
        }
    }
}
