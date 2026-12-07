package com.sep.bankservice.config;

import com.sep.bankservice.entities.BankMerchant;
import com.sep.bankservice.repositories.BankMerchantRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ReadListener;
import jakarta.servlet.ServletException;
import jakarta.servlet.ServletInputStream;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletRequestWrapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.core.env.Environment;
import org.springframework.web.filter.OncePerRequestFilter;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeParseException;
import java.util.HexFormat;
import java.util.Optional;

public class HmacAuthFilter extends OncePerRequestFilter {

    public static final String MERCHANT_ATTRIBUTE = "authMerchantId";

    private static final String ALGORITHM = "HmacSHA256";
    private static final Duration MAX_CLOCK_SKEW = Duration.ofMinutes(5);

    private final BankMerchantRepository merchantRepository;
    private final Environment environment;

    public HmacAuthFilter(BankMerchantRepository merchantRepository, Environment environment) {
        this.merchantRepository = merchantRepository;
        this.environment = environment;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/bank/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        byte[] body = request.getInputStream().readAllBytes();

        String merchantId = request.getHeader("X-Merchant-Id");
        String timestamp = request.getHeader("X-Timestamp");
        String signature = request.getHeader("X-Signature");

        if (merchantId == null || timestamp == null || signature == null || !isFresh(timestamp)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        Optional<BankMerchant> merchant = merchantRepository.findByBankMerchantId(merchantId);
        String secret = merchant.map(m -> environment.getProperty(m.getHmacSecretRef())).orElse(null);
        if (secret == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        String message = timestamp + "\n" + request.getMethod() + "\n" + request.getRequestURI()
                + "\n" + new String(body, StandardCharsets.UTF_8);
        byte[] expected = hmac(secret, message).getBytes(StandardCharsets.UTF_8);
        byte[] received = signature.getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, received)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        request.setAttribute(MERCHANT_ATTRIBUTE, merchantId);
        chain.doFilter(new CachedBodyRequest(request, body), response);
    }

    private boolean isFresh(String timestamp) {
        try {
            Duration age = Duration.between(Instant.parse(timestamp), Instant.now()).abs();
            return age.compareTo(MAX_CLOCK_SKEW) <= 0;
        } catch (DateTimeParseException e) {
            return false;
        }
    }

    private String hmac(String secret, String data) {
        try {
            Mac mac = Mac.getInstance(ALGORITHM);
            mac.init(new SecretKeySpec(secret.getBytes(StandardCharsets.UTF_8), ALGORITHM));
            return HexFormat.of().formatHex(mac.doFinal(data.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HMAC computation failed", e);
        }
    }

    private static class CachedBodyRequest extends HttpServletRequestWrapper {

        private final byte[] body;

        CachedBodyRequest(HttpServletRequest request, byte[] body) {
            super(request);
            this.body = body;
        }

        @Override
        public ServletInputStream getInputStream() {
            ByteArrayInputStream stream = new ByteArrayInputStream(body);
            return new ServletInputStream() {
                @Override
                public int read() {
                    return stream.read();
                }

                @Override
                public boolean isFinished() {
                    return stream.available() == 0;
                }

                @Override
                public boolean isReady() {
                    return true;
                }

                @Override
                public void setReadListener(ReadListener listener) {
                }
            };
        }
    }
}