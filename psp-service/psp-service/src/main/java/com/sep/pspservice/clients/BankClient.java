package com.sep.pspservice.clients;

import com.sep.pspservice.dto.responses.BankInitResponse;
import com.sep.pspservice.dto.responses.BankStatusResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigDecimal;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.time.Instant;
import java.util.HexFormat;

@Component
public class BankClient {

    private static final String INIT_PATH = "/api/bank/payments";
    private static final String STATUS_PATH = "/api/bank/payments/status";
    private static final String ALGORITHM = "HmacSHA256";

    private final RestClient restClient;
    private final String hmacSecret;

    public BankClient(@Value("${psp.bank.base-url}") String baseUrl,
                      @Value("${psp.bank.hmac-secret}") String hmacSecret) {
        this.restClient = RestClient.builder().baseUrl(baseUrl).build();
        this.hmacSecret = hmacSecret;
    }

    public BankInitResponse initPayment(String bankMerchantId,
                                        BigDecimal amount,
                                        String currency,
                                        String stan,
                                        Instant pspTimestamp) {
        String body = "{\"merchantId\":\"" + bankMerchantId + "\","
                + "\"amount\":" + amount.toPlainString() + ","
                + "\"currency\":\"" + currency + "\","
                + "\"stan\":\"" + stan + "\","
                + "\"pspTimestamp\":\"" + pspTimestamp + "\"}";

        String timestamp = Instant.now().toString();
        String signature = sign(timestamp + "\nPOST\n" + INIT_PATH + "\n" + body);

        return restClient.post()
                .uri(INIT_PATH)
                .contentType(MediaType.APPLICATION_JSON)
                .header("X-Merchant-Id", bankMerchantId)
                .header("X-Timestamp", timestamp)
                .header("X-Signature", signature)
                .body(body)
                .retrieve()
                .body(BankInitResponse.class);
    }

    public BankStatusResponse getStatus(String bankMerchantId, String stan, Instant pspTimestamp) {
        String timestamp = Instant.now().toString();
        String signature = sign(timestamp + "\nGET\n" + STATUS_PATH + "\n");

        return restClient.get()
                .uri(uriBuilder -> uriBuilder
                        .path(STATUS_PATH)
                        .queryParam("merchantId", bankMerchantId)
                        .queryParam("stan", stan)
                        .queryParam("pspTimestamp", pspTimestamp.toString())
                        .build())
                .header("X-Merchant-Id", bankMerchantId)
                .header("X-Timestamp", timestamp)
                .header("X-Signature", signature)
                .retrieve()
                .body(BankStatusResponse.class);
    }

    private String sign(String message) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(hmacSecret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(message.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }
}