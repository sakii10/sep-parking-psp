package com.sep.bankservice.utils;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.math.BigInteger;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.HexFormat;

@Component
public class PanHasher {

    private static final String ALGORITHM = "HmacSHA256";

    private final SecretKeySpec key;

    public PanHasher(@Value("${bank.pan-hmac-secret}") String secret) {
        this.key = new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM);
    }

    public String hashPan(String pan) {
        return HexFormat.of().formatHex(hmac("PAN:" + pan));
    }

    public String expectedCvv(String pan, LocalDate expiryDate) {
        byte[] digest = hmac("CVV:" + pan + ":" + YearMonth.from(expiryDate));
        int cvv = new BigInteger(1, digest).mod(BigInteger.valueOf(1000)).intValue();
        return String.format("%03d", cvv);
    }

    public boolean cvvMatches(String pan, LocalDate expiryDate, String enteredCvv) {
        byte[] expected = expectedCvv(pan, expiryDate).getBytes(StandardCharsets.UTF_8);
        byte[] entered = enteredCvv.getBytes(StandardCharsets.UTF_8);
        return MessageDigest.isEqual(expected, entered);
    }

    private byte[] hmac(String data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(key);
            return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }
}