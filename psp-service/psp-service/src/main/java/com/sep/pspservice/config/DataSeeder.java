package com.sep.pspservice.config;

import com.sep.pspservice.entities.Merchant;
import com.sep.pspservice.entities.MerchantPaymentMethod;
import com.sep.pspservice.entities.PaymentMethod;
import com.sep.pspservice.repositories.MerchantPaymentMethodRepository;
import com.sep.pspservice.repositories.MerchantRepository;
import com.sep.pspservice.repositories.PaymentMethodRepository;
import com.sep.pspservice.util.ApiKeyHasher;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "psp.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private static final String MERCHANT_ID = "PARKING";
    private static final String API_KEY = "dev-only-parking-api-key";

    private final MerchantRepository merchantRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final MerchantPaymentMethodRepository merchantPaymentMethodRepository;

    @Value("${psp.bank.merchant-id}")
    private String bankMerchantId;

    @Override
    @Transactional
    public void run(String... args) {
        if (merchantRepository.findByMerchantId(MERCHANT_ID).isPresent()) {
            return;
        }

        Merchant merchant = new Merchant();
        merchant.setMerchantId(MERCHANT_ID);
        merchant.setName("Parking Servis");
        merchant.setApiKeyHash(ApiKeyHasher.hash(API_KEY));
        merchant.setCallbackUrl("http://localhost:8081/api/parking/payments/callback");
        merchant.setSuccessUrl("http://localhost:8081/payment/success");
        merchant.setFailedUrl("http://localhost:8081/payment/failed");
        merchant.setErrorUrl("http://localhost:8081/payment/error");
        merchantRepository.save(merchant);

        PaymentMethod card = createMethod("CARD", "Pay with card");
        PaymentMethod qr = createMethod("QR", "Pay with QR code");

        subscribe(merchant, card, true);
        subscribe(merchant, qr, false);

        log.info("Seeded merchant {} with API key {}", MERCHANT_ID, API_KEY);
    }

    private PaymentMethod createMethod(String code, String name) {
        return paymentMethodRepository.findByCode(code).orElseGet(() -> {
            PaymentMethod method = new PaymentMethod();
            method.setCode(code);
            method.setName(name);
            return paymentMethodRepository.save(method);
        });
    }

    private void subscribe(Merchant merchant, PaymentMethod method, boolean active) {
        MerchantPaymentMethod subscription = new MerchantPaymentMethod();
        subscription.setMerchant(merchant);
        subscription.setPaymentMethod(method);
        subscription.setProviderMerchantId(bankMerchantId);
        subscription.setConfigRef("psp.bank.hmac-secret");
        subscription.setActive(active);
        merchantPaymentMethodRepository.save(subscription);
    }
}