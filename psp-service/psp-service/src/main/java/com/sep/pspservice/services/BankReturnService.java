package com.sep.pspservice.services;

import com.sep.pspservice.clients.BankClient;
import com.sep.pspservice.dto.responses.BankStatusResponse;
import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.enums.PspTransactionStatus;
import com.sep.pspservice.enums.StatusSource;
import com.sep.pspservice.repositories.PspTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.web.util.UriComponentsBuilder;
import org.springframework.scheduling.annotation.Scheduled;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class BankReturnService {

    private final PspTransactionRepository transactionRepository;
    private final StatusService statusService;
    private final BankClient bankClient;
    private final TransactionTemplate transactionTemplate;

    @Value("${psp.bank.merchant-id}")
    private String bankMerchantId;

    public Optional<String> handleReturn(String paymentId) {
        UUID transactionId = transactionTemplate.execute(status -> transactionRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"))
                .getId());

        syncWithBank(transactionId);

        return transactionTemplate.execute(status -> redirectFor(paymentId));
    }

    @Scheduled(fixedDelay = 30000)
    public void syncAllPending() {
        List<UUID> ids = transactionTemplate.execute(status -> transactionRepository
                .findByStatusAndUpdatedAtBefore(PspTransactionStatus.PENDING, Instant.now().minusSeconds(30))
                .stream()
                .map(PspTransaction::getId)
                .toList());

        for (UUID id : ids) {
            syncWithBank(id);
        }
    }

    public void syncWithBank(UUID transactionId) {
        LoadedTransaction loaded = transactionTemplate.execute(status -> load(transactionId));
        if (loaded == null || loaded.status() != PspTransactionStatus.PENDING) {
            return;
        }

        BankStatusResponse bank;
        try {
            bank = bankClient.getStatus(bankMerchantId, loaded.stan(), loaded.pspTimestamp());
        } catch (RuntimeException e) {
            return;
        }
        if (bank == null) {
            return;
        }

        PspTransactionStatus next = mapBankStatus(bank.status());
        if (next == null) {
            return;
        }
        transactionTemplate.executeWithoutResult(status -> apply(loaded.id(), bank, next));
    }

    private void apply(UUID transactionId, BankStatusResponse bank, PspTransactionStatus next) {
        boolean changed = statusService.transition(transactionId,
                PspTransactionStatus.PENDING, next, StatusSource.POLLER, "BANK_STATUS_CHECKED");
        if (!changed) {
            return;
        }
        Instant now = Instant.now();
        transactionRepository.attachBankResult(transactionId, bank.globalTransactionId(), bank.acquirerTimestamp(), now);
        transactionRepository.scheduleCallback(transactionId, now, now);
    }

    private PspTransactionStatus mapBankStatus(String bankStatus) {
        return switch (bankStatus) {
            case "RESERVED" -> PspTransactionStatus.SUCCESS;
            case "FAILED" -> PspTransactionStatus.FAILED;
            case "EXPIRED" -> PspTransactionStatus.EXPIRED;
            case "ERROR" -> PspTransactionStatus.ERROR;
            default -> null;
        };
    }

    private LoadedTransaction load(UUID transactionId) {
        return transactionRepository.findById(transactionId)
                .map(t -> new LoadedTransaction(t.getId(), t.getStatus(), t.getStan(), t.getPspTimestamp()))
                .orElse(null);
    }

    private Optional<String> redirectFor(String paymentId) {
        PspTransaction transaction = transactionRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));
        String orderId = transaction.getMerchantOrderId();

        return switch (transaction.getStatus()) {
            case SUCCESS -> Optional.of(withOrder(transaction.getMerchant().getSuccessUrl(), orderId));
            case FAILED -> Optional.of(withOrder(transaction.getMerchant().getFailedUrl(), orderId));
            case ERROR, EXPIRED, REFUNDED -> Optional.of(withOrder(transaction.getMerchant().getErrorUrl(), orderId));
            case CREATED, PENDING -> Optional.empty();
        };
    }

    private String withOrder(String url, String orderId) {
        return UriComponentsBuilder.fromUriString(url).queryParam("orderId", orderId).build().toUriString();
    }

    private record LoadedTransaction(UUID id, PspTransactionStatus status, String stan, Instant pspTimestamp) {
    }
}