package com.sep.pspservice.dto.responses;

import java.time.Instant;

public record BankStatusResponse(String status,
                                 String stan,
                                 String globalTransactionId,
                                 Instant acquirerTimestamp) {
}