package com.sep.pspservice.services;

import com.sep.pspservice.clients.ParkingCallbackClient;
import com.sep.pspservice.dto.responses.CallbackPayload;
import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.enums.CallbackStatus;
import com.sep.pspservice.repositories.PspTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.scheduling.annotation.Scheduled;


@Service
@RequiredArgsConstructor
public class CallbackService {

    private final PspTransactionRepository transactionRepository;
    private final ParkingCallbackClient parkingClient;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelay = 10000)
    public void deliverDue() {
        List<DueCallback> due = transactionTemplate.execute(status ->
                transactionRepository.findDueCallbacks(CallbackStatus.PENDING, Instant.now())
                        .stream()
                        .map(this::toDue)
                        .toList());

        for (DueCallback callback : due) {
            deliver(callback);
        }
    }

    private void deliver(DueCallback callback) {
        try {
            parkingClient.send(callback.url(), callback.payload());
        } catch (RuntimeException e) {
            transactionTemplate.executeWithoutResult(status -> {
                Instant now = Instant.now();
                transactionRepository.recordCallbackAttempt(
                        callback.id(), now.plus(backoff(callback.attempts() + 1)), now);
            });
            return;
        }
        transactionTemplate.executeWithoutResult(status ->
                transactionRepository.markCallbackDelivered(callback.id(), Instant.now()));
    }

    private Duration backoff(int attempt) {
        long seconds = Math.min(300L, 5L << Math.min(attempt, 6));
        return Duration.ofSeconds(seconds);
    }

    private DueCallback toDue(PspTransaction transaction) {
        CallbackPayload payload = new CallbackPayload(
                transaction.getMerchantOrderId(),
                transaction.getStatus().name(),
                transaction.getGlobalTransactionId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                transaction.getAcquirerTimestamp());
        return new DueCallback(transaction.getId(),
                transaction.getMerchant().getCallbackUrl(),
                transaction.getCallbackAttempts(),
                payload);
    }

    private record DueCallback(UUID id, String url, int attempts, CallbackPayload payload) {
    }
}