package com.sep.parkingservice.clients;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Component
public class PspClient {

    private final RestClient restClient;
    private final String merchantId;
    private final String apiKey;

    public PspClient(@Value("${parking.psp.base-url}") String baseUrl,
                     @Value("${parking.psp.merchant-id}") String merchantId,
                     @Value("${parking.psp.api-key}") String apiKey) {
        SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
        factory.setConnectTimeout(Duration.ofSeconds(3));
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.restClient = RestClient.builder().baseUrl(baseUrl).requestFactory(factory).build();
        this.merchantId = merchantId;
        this.apiKey = apiKey;
    }

    public PspInitResponse initTransaction(String merchantOrderId,
                                           Instant merchantTimestamp,
                                           BigDecimal amount,
                                           String currency) {
        PspInitRequest body = new PspInitRequest(merchantId, merchantOrderId, merchantTimestamp, amount, currency);
        return restClient.post()
                .uri("/api/psp/transactions")
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Merchant-Id", merchantId)
                .header("X-Api-Key", apiKey)
                .body(body)
                .retrieve()
                .body(PspInitResponse.class);
    }

    public PspStatusResponse getStatus(String merchantOrderId) {
        return restClient.get()
                .uri("/api/psp/transactions/{merchantOrderId}", merchantOrderId)
                .header("X-Merchant-Id", merchantId)
                .header("X-Api-Key", apiKey)
                .retrieve()
                .body(PspStatusResponse.class);
    }

    public record PspInitRequest(String merchantId,
                                 String merchantOrderId,
                                 Instant merchantTimestamp,
                                 BigDecimal amount,
                                 String currency) {
    }

    public record PspInitResponse(UUID transactionId, String redirectUrl) {
    }

    public record PspStatusResponse(String merchantOrderId,
                                    String status,
                                    String globalTransactionId,
                                    BigDecimal amount,
                                    String currency,
                                    Instant acquirerTimestamp) {
    }
}