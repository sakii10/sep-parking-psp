package com.sep.pspservice.services;

import com.sep.pspservice.dto.requests.InitTransactionRequest;
import com.sep.pspservice.dto.responses.InitTransactionResponse;
import com.sep.pspservice.entities.Merchant;
import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.enums.PspTransactionStatus;
import com.sep.pspservice.enums.StatusSource;
import com.sep.pspservice.repositories.MerchantRepository;
import com.sep.pspservice.repositories.PspTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;

@Service
@RequiredArgsConstructor
public class TransactionInitService {

    private final MerchantRepository merchantRepository;
    private final PspTransactionRepository transactionRepository;
    private final StatusService statusService;

    @Value("${psp.public-base-url}")
    private String publicBaseUrl;

    @Value("${psp.transaction-ttl}")
    private Duration transactionTtl;

    @Transactional
    public InitTransactionResponse initialize(InitTransactionRequest request) {
        Merchant merchant = merchantRepository.findByMerchantId(request.merchantId())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Merchant not found"));

        PspTransaction transaction = transactionRepository
                .findByMerchant_MerchantIdAndMerchantOrderId(request.merchantId(), request.merchantOrderId())
                .map(existing -> checkSameData(existing, request))
                .orElseGet(() -> createTransaction(merchant, request));

        return new InitTransactionResponse(
                transaction.getId(),
                publicBaseUrl + "/pay/" + transaction.getId());
    }

    private PspTransaction checkSameData(PspTransaction existing, InitTransactionRequest request) {
        boolean sameAmount = existing.getAmount().compareTo(request.amount()) == 0;
        boolean sameCurrency = existing.getCurrency().equals(request.currency());
        if (!sameAmount || !sameCurrency) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Order already exists with different data");
        }
        return existing;
    }

    private PspTransaction createTransaction(Merchant merchant, InitTransactionRequest request) {
        PspTransaction transaction = new PspTransaction();
        transaction.setMerchant(merchant);
        transaction.setMerchantOrderId(request.merchantOrderId());
        transaction.setMerchantTimestamp(request.merchantTimestamp());
        transaction.setAmount(request.amount());
        transaction.setCurrency(request.currency());
        transaction.setExpiresAt(Instant.now().plus(transactionTtl));

        PspTransaction saved = transactionRepository.save(transaction);
        statusService.logStatus(saved, null, PspTransactionStatus.CREATED, StatusSource.USER, "TRANSACTION_CREATED");
        return saved;
    }
}