package com.sep.pspservice.services;

import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.entities.TransactionStatusHistory;
import com.sep.pspservice.enums.PspTransactionStatus;
import com.sep.pspservice.enums.StatusSource;
import com.sep.pspservice.repositories.PspTransactionRepository;
import com.sep.pspservice.repositories.TransactionStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class StatusService {

    private final PspTransactionRepository transactionRepository;
    private final TransactionStatusHistoryRepository historyRepository;

    @Transactional
    public boolean transition(UUID transactionId,
                              PspTransactionStatus expected,
                              PspTransactionStatus next,
                              StatusSource source,
                              String reason) {
        if (!expected.canTransitionTo(next)) {
            throw new IllegalStateException("Illegal transition " + expected + " -> " + next);
        }
        int updated = transactionRepository.transition(transactionId, expected, next, Instant.now());
        if (updated == 0) {
            return false;
        }
        logStatus(transactionRepository.getReferenceById(transactionId), expected, next, source, reason);
        return true;
    }

    @Transactional
    public void logStatus(PspTransaction transaction,
                          PspTransactionStatus oldStatus,
                          PspTransactionStatus newStatus,
                          StatusSource source,
                          String reason) {
        TransactionStatusHistory history = new TransactionStatusHistory();
        history.setTransaction(transaction);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setSource(source);
        history.setReason(reason);
        historyRepository.save(history);
    }
}