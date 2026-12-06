package com.sep.bankservice.controllers;

import com.sep.bankservice.dto.requests.InitPaymentRequest;
import com.sep.bankservice.dto.responses.InitPaymentResponse;
import com.sep.bankservice.dto.responses.PaymentStatusResponse;
import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.repositories.BankTransactionRepository;
import com.sep.bankservice.services.PaymentInitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;

@RestController
@RequestMapping("/api/bank/payments")
@RequiredArgsConstructor
public class PspPaymentController {

    private final PaymentInitService paymentInitService;
    private final BankTransactionRepository transactionRepository;

    @PostMapping
    public InitPaymentResponse initialize(@Valid @RequestBody InitPaymentRequest request) {
        return paymentInitService.initialize(request);
    }

    @GetMapping("/status")
    public PaymentStatusResponse status(@RequestParam String merchantId,
                                        @RequestParam String stan,
                                        @RequestParam Instant pspTimestamp) {
        BankTransaction transaction = transactionRepository
                .findByBankMerchant_BankMerchantIdAndStanAndPspTimestamp(merchantId, stan, pspTimestamp)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));

        return new PaymentStatusResponse(
                transaction.getStatus(),
                transaction.getStan(),
                transaction.getId().toString(),
                transaction.getAcquirerTimestamp());
    }
}