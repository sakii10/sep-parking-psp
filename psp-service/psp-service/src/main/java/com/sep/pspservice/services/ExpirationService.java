package com.sep.pspservice.services;

import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.enums.PspTransactionStatus;
import com.sep.pspservice.enums.StatusSource;
import com.sep.pspservice.repositories.PspTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ExpirationService {

    private final PspTransactionRepository transactionRepository;
    private final StatusService statusService;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelay = 60000)
    public void expireOpenTransactions() {
        List<UUID> ids = transactionTemplate.execute(status -> transactionRepository
                .findByStatusInAndExpiresAtBefore(List.of(PspTransactionStatus.CREATED), Instant.now())
                .stream()
                .map(PspTransaction::getId)
                .toList());

        for (UUID id : ids) {
            transactionTemplate.executeWithoutResult(status -> {
                boolean changed = statusService.transition(id,
                        PspTransactionStatus.CREATED, PspTransactionStatus.EXPIRED,
                        StatusSource.SYSTEM, "TRANSACTION_EXPIRED");
                if (changed) {
                    Instant now = Instant.now();
                    transactionRepository.scheduleCallback(id, now, now);
                }
            });
        }
    }
}