package com.sep.pspservice.dto.requests;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.time.Instant;

public record InitTransactionRequest(
        @NotBlank String merchantId,
        @NotBlank String merchantOrderId,
        @NotNull Instant merchantTimestamp,
        @NotNull @Positive BigDecimal amount,
        @NotBlank @Pattern(regexp = "^[A-Z]{3}$") String currency) {
}