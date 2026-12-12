package com.sep.pspservice.controllers;

import com.sep.pspservice.dto.requests.InitTransactionRequest;
import com.sep.pspservice.dto.responses.InitTransactionResponse;
import com.sep.pspservice.services.TransactionInitService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/psp/transactions")
@RequiredArgsConstructor
public class MerchantTransactionController {

    private final TransactionInitService transactionInitService;

    @PostMapping
    public InitTransactionResponse initialize(@Valid @RequestBody InitTransactionRequest request) {
        return transactionInitService.initialize(request);
    }
}