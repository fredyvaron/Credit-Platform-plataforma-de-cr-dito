package com.fredy.credits_service.dto;

import com.fredy.credits_service.entity.BankAccountType;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

import java.math.BigDecimal;

public record DisbursementRequest(
        @Size(max = 120) String bankName,
        BankAccountType accountType,
        @Pattern(regexp = "^[0-9]{4,34}$", message = "Debe contener entre 4 y 34 dígitos")
        String accountNumber,
        @Size(max = 255) String transactionReference,
        @DecimalMin(value = "0.01", message = "Debe ser mayor que cero")
        @Digits(integer = 17, fraction = 2, message = "Admite hasta 17 enteros y 2 decimales")
        BigDecimal netAmount) {
}
