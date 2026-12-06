package com.sep.bankservice.services;

import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.entities.BankTransactionStatusHistory;
import com.sep.bankservice.enums.BankTransactionStatus;
import com.sep.bankservice.repositories.BankTransactionRepository;
import com.sep.bankservice.repositories.BankTransactionStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class TransactionStatusService {

    private final BankTransactionRepository transactionRepository;
    private final BankTransactionStatusHistoryRepository historyRepository;

    @Transactional
    public boolean transition(UUID transactionId,
                              BankTransactionStatus expected,
                              BankTransactionStatus next,
                              String reason) {
        if (!expected.canTransitionTo(next)) {
            throw new IllegalStateException("Illegal transition " + expected + " -> " + next);
        }
        int updated = transactionRepository.transition(transactionId, expected, next, Instant.now());
        if (updated == 0) {
            return false;
        }
        logStatus(transactionRepository.getReferenceById(transactionId), expected, next, reason);
        return true;
    }

    @Transactional
    public void logStatus(BankTransaction transaction,
                          BankTransactionStatus oldStatus,
                          BankTransactionStatus newStatus,
                          String reason) {
        BankTransactionStatusHistory history = new BankTransactionStatusHistory();
        history.setTransaction(transaction);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setReason(reason);
        historyRepository.save(history);
    }
}