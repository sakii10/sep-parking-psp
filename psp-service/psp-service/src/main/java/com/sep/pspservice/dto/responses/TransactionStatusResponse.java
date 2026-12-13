package com.sep.pspservice.dto.responses;

import java.math.BigDecimal;
import java.time.Instant;

public record TransactionStatusResponse(String merchantOrderId,
                                        String status,
                                        String globalTransactionId,
                                        BigDecimal amount,
                                        String currency,
                                        Instant acquirerTimestamp) {
}