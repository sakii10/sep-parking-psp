package com.sep.pspservice.services;

import com.sep.pspservice.clients.BankClient;
import com.sep.pspservice.dto.responses.BankInitResponse;
import com.sep.pspservice.dto.responses.PaymentPageData;
import com.sep.pspservice.dto.responses.PaymentPageData.MethodOption;
import com.sep.pspservice.entities.MerchantPaymentMethod;
import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.enums.PspTransactionStatus;
import com.sep.pspservice.enums.StatusSource;
import com.sep.pspservice.repositories.MerchantPaymentMethodRepository;
import com.sep.pspservice.repositories.PaymentMethodRepository;
import com.sep.pspservice.repositories.PspTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class PaymentSelectionService {

    private final PspTransactionRepository transactionRepository;
    private final MerchantPaymentMethodRepository merchantPaymentMethodRepository;
    private final PaymentMethodRepository paymentMethodRepository;
    private final StatusService statusService;
    private final BankClient bankClient;
    private final TransactionTemplate transactionTemplate;

    @Value("${psp.bank.payment-url-ttl:10m}")
    private Duration bankPaymentUrlTtl;

    public PaymentPageData getPageData(UUID transactionId) {
        return transactionTemplate.execute(status -> {
            PspTransaction transaction = loadOpenTransaction(transactionId);
            List<MethodOption> methods = merchantPaymentMethodRepository
                    .findActiveByMerchantId(transaction.getMerchant().getId())
                    .stream()
                    .map(m -> new MethodOption(m.getPaymentMethod().getCode(), m.getPaymentMethod().getName()))
                    .toList();
            return new PaymentPageData(transaction.getAmount(), transaction.getCurrency(), methods);
        });
    }

    public String selectMethod(UUID transactionId, String methodCode) {
        PreparedPayment prepared = transactionTemplate.execute(status -> prepare(transactionId, methodCode));

        BankInitResponse bankResponse;
        try {
            bankResponse = bankClient.initPayment(
                    prepared.providerMerchantId(),
                    prepared.amount(),
                    prepared.currency(),
                    prepared.stan(),
                    prepared.pspTimestamp());
            if (bankResponse == null || bankResponse.paymentUrl() == null) {
                throw new IllegalStateException("Empty bank response");
            }
        } catch (RuntimeException e) {
            statusService.transition(transactionId, PspTransactionStatus.CREATED, PspTransactionStatus.ERROR,
                    StatusSource.SYSTEM, "BANK_INIT_FAILED");
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Bank is not available");
        }

        transactionTemplate.executeWithoutResult(status -> attach(prepared, bankResponse));
        return bankResponse.paymentUrl();
    }

    private PreparedPayment prepare(UUID transactionId, String methodCode) {
        PspTransaction transaction = loadOpenTransaction(transactionId);
        MerchantPaymentMethod subscription = merchantPaymentMethodRepository
                .findActiveByMerchantIdAndCode(transaction.getMerchant().getId(), methodCode)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Payment method not available"));

        return new PreparedPayment(
                transactionId,
                subscription.getPaymentMethod().getId(),
                subscription.getProviderMerchantId(),
                transaction.getAmount(),
                transaction.getCurrency(),
                UUID.randomUUID().toString().replace("-", ""),
                Instant.now().truncatedTo(ChronoUnit.MILLIS));
    }

    private void attach(PreparedPayment prepared, BankInitResponse bankResponse) {
        Instant now = Instant.now();
        int attached = transactionRepository.attachPayment(
                prepared.transactionId(),
                PspTransactionStatus.CREATED,
                paymentMethodRepository.getReferenceById(prepared.paymentMethodId()),
                prepared.stan(),
                prepared.pspTimestamp(),
                bankResponse.paymentId(),
                bankResponse.paymentUrl(),
                now.plus(bankPaymentUrlTtl),
                now);
        if (attached == 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Payment already started");
        }

        boolean changed = statusService.transition(prepared.transactionId(),
                PspTransactionStatus.CREATED, PspTransactionStatus.PENDING,
                StatusSource.USER, "PAYMENT_METHOD_SELECTED");
        if (!changed) {
            throw new IllegalStateException("Transaction changed during method selection");
        }
    }

    private PspTransaction loadOpenTransaction(UUID transactionId) {
        PspTransaction transaction = transactionRepository.findById(transactionId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Transaction not found"));
        boolean open = transaction.getStatus() == PspTransactionStatus.CREATED
                && transaction.getExpiresAt().isAfter(Instant.now());
        if (!open) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transaction is not open");
        }
        return transaction;
    }

    private record PreparedPayment(UUID transactionId,
                                   UUID paymentMethodId,
                                   String providerMerchantId,
                                   BigDecimal amount,
                                   String currency,
                                   String stan,
                                   Instant pspTimestamp) {
    }
}