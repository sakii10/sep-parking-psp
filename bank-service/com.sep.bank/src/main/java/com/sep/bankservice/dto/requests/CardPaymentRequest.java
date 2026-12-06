package com.sep.bankservice.dto.requests;

public record CardPaymentRequest(String pan, String cardHolderName, String expiry, String cvv) {
}
