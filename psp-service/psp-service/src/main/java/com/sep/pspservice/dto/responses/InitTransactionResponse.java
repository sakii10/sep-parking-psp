package com.sep.pspservice.dto.responses;

import java.util.UUID;

public record InitTransactionResponse(UUID transactionId, String redirectUrl) {
}