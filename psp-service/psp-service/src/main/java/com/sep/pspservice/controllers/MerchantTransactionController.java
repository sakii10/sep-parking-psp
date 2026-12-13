package com.sep.pspservice.controllers;

import com.sep.pspservice.config.ApiKeyAuthFilter;
import com.sep.pspservice.dto.requests.InitTransactionRequest;
import com.sep.pspservice.dto.responses.InitTransactionResponse;
import com.sep.pspservice.dto.responses.TransactionStatusResponse;
import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.repositories.PspTransactionRepository;
import com.sep.pspservice.services.TransactionInitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestAttribute;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api/psp/transactions")
@RequiredArgsConstructor
public class MerchantTransactionController {

    private final TransactionInitService transactionInitService;
    private final PspTransactionRepository transactionRepository;

    @PostMapping
    public InitTransactionResponse initialize(@Valid @RequestBody InitTransactionRequest request,
                                              @RequestAttribute(ApiKeyAuthFilter.MERCHANT_ATTRIBUTE) String authMerchantId) {
        if (!authMerchantId.equals(request.merchantId())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Merchant mismatch");
        }
        return transactionInitService.initialize(request);
    }

    @GetMapping("/{merchantOrderId}")
    public TransactionStatusResponse status(@PathVariable("merchantOrderId") String merchantOrderId,
                                            @RequestAttribute(ApiKeyAuthFilter.MERCHANT_ATTRIBUTE) String authMerchantId) {
        PspTransaction transaction = transactionRepository
                .findByMerchant_MerchantIdAndMerchantOrderId(authMerchantId, merchantOrderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        return new TransactionStatusResponse(
                transaction.getMerchantOrderId(),
                transaction.getStatus().name(),
                transaction.getGlobalTransactionId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getAcquirerTimestamp());
    }
}