package com.sep.pspservice.config;

import com.sep.pspservice.entities.Merchant;
import com.sep.pspservice.repositories.MerchantRepository;
import com.sep.pspservice.util.ApiKeyHasher;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.util.Optional;

public class ApiKeyAuthFilter extends OncePerRequestFilter {

    public static final String MERCHANT_ATTRIBUTE = "authMerchantId";

    private final MerchantRepository merchantRepository;

    public ApiKeyAuthFilter(MerchantRepository merchantRepository) {
        this.merchantRepository = merchantRepository;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return !request.getRequestURI().startsWith("/api/psp/");
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String merchantId = request.getHeader("X-Merchant-Id");
        String apiKey = request.getHeader("X-Api-Key");

        if (merchantId == null || apiKey == null) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        Optional<Merchant> merchant = merchantRepository.findByMerchantId(merchantId);
        if (merchant.isEmpty()) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        byte[] expected = merchant.get().getApiKeyHash().getBytes(StandardCharsets.UTF_8);
        byte[] received = ApiKeyHasher.hash(apiKey).getBytes(StandardCharsets.UTF_8);
        if (!MessageDigest.isEqual(expected, received)) {
            response.setStatus(HttpServletResponse.SC_UNAUTHORIZED);
            return;
        }

        request.setAttribute(MERCHANT_ATTRIBUTE, merchantId);
        chain.doFilter(request, response);
    }
}