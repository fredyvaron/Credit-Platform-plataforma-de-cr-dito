package com.fredy.credits_service;

import com.fredy.credits_service.service.BankAccountEncryptionService;
import org.junit.jupiter.api.Test;

import java.util.Base64;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class BankAccountEncryptionServiceTest {
    private static final String KEY = "0123456789abcdef".repeat(4);
    private final BankAccountEncryptionService encryption = new BankAccountEncryptionService(KEY);

    @Test
    void encryptsAccountNumbersWithRandomAuthenticatedEncryption() {
        String accountNumber = "123456789012";

        String first = encryption.encrypt(accountNumber);
        String second = encryption.encrypt(accountNumber);

        assertNotEquals(first, second);
        assertNotEquals(accountNumber, first);
        assertEquals(accountNumber.length() + 12 + 16, Base64.getDecoder().decode(first).length);
    }

    @Test
    void refusesToEncryptWithoutAConfiguredKey() {
        BankAccountEncryptionService missingKey = new BankAccountEncryptionService("");

        assertThrows(RuntimeException.class, () -> missingKey.encrypt("1234567890"));
    }
}
