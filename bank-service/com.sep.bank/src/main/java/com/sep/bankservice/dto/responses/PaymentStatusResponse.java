package com.sep.bankservice.dto.responses;

import com.sep.bankservice.enums.BankTransactionStatus;

import java.time.Instant;

public record PaymentStatusResponse(
        BankTransactionStatus status,
        String stan,
        String globalTransactionId,
        Instant acquirerTimestamp) {
}