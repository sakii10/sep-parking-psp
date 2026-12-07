package com.sep.bankservice.services;

import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.enums.BankTransactionStatus;
import com.sep.bankservice.repositories.BankTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

import java.time.Instant;
import java.util.List;

@Component
@RequiredArgsConstructor
public class ExpiredTransactionJob {

    private final BankTransactionRepository transactionRepository;
    private final TransactionStatusService statusService;

    @Scheduled(fixedDelay = 60000)
    public void expireOldTransactions() {
        List<BankTransaction> expired = transactionRepository
                .findByStatusAndPaymentUrlExpiresAtBefore(BankTransactionStatus.CREATED, Instant.now());

        for (BankTransaction transaction : expired) {
            statusService.transition(transaction.getId(),
                    BankTransactionStatus.CREATED,
                    BankTransactionStatus.EXPIRED,
                    "PAYMENT_URL_EXPIRED");
        }
    }
}