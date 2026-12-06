package com.sep.bankservice.services;

import com.sep.bankservice.dto.requests.InitPaymentRequest;
import com.sep.bankservice.dto.responses.InitPaymentResponse;
import com.sep.bankservice.entities.BankMerchant;
import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.enums.BankTransactionStatus;
import com.sep.bankservice.repositories.BankMerchantRepository;
import com.sep.bankservice.repositories.BankTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentInitService {

    private final BankMerchantRepository merchantRepository;
    private final BankTransactionRepository transactionRepository;
    private final TransactionStatusService statusService;

    @Value("${bank.public-base-url}")
    private String publicBaseUrl;

    @Value("${bank.payment-url-ttl}")
    private Duration paymentUrlTtl;

    @Transactional
    public InitPaymentResponse initialize(InitPaymentRequest request) {
        BankMerchant merchant = merchantRepository.findByBankMerchantId(request.merchantId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Merchant not found"));

        BankTransaction transaction = transactionRepository
                .findByBankMerchant_BankMerchantIdAndStanAndPspTimestamp(
                        request.merchantId(), request.stan(), request.pspTimestamp())
                .map(existing -> checkSameData(existing, request))
                .orElseGet(() -> createTransaction(merchant, request));

        return new InitPaymentResponse(
                publicBaseUrl + "/pay/" + transaction.getPaymentId(),
                transaction.getPaymentId());
    }

    private BankTransaction checkSameData(BankTransaction existing, InitPaymentRequest request) {
        boolean sameAmount = existing.getAmount().compareTo(request.amount()) == 0;
        boolean sameCurrency = existing.getCurrency().equals(request.currency());
        if (!sameAmount || !sameCurrency) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transaction already exists with different data");
        }
        return existing;
    }

    private BankTransaction createTransaction(BankMerchant merchant, InitPaymentRequest request) {
        BankTransaction transaction = new BankTransaction();
        transaction.setBankMerchant(merchant);
        transaction.setStan(request.stan());
        transaction.setPspTimestamp(request.pspTimestamp());
        transaction.setAmount(request.amount());
        transaction.setCurrency(request.currency());
        transaction.setPaymentId(UUID.randomUUID().toString());
        transaction.setPaymentUrlExpiresAt(Instant.now().plus(paymentUrlTtl));

        BankTransaction saved = transactionRepository.save(transaction);
        statusService.logStatus(saved, null, BankTransactionStatus.CREATED, "TRANSACTION_CREATED");
        return saved;
    }
}