package com.sep.parkingservice.dto.requests;

import java.math.BigDecimal;
import java.time.Instant;

public record PspCallbackRequest(String merchantOrderId,
                                 String status,
                                 String globalTransactionId,
                                 BigDecimal amount,
                                 String currency,
                                 Instant acquirerTimestamp) {
}