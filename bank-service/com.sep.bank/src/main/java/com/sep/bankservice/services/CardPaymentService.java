package com.sep.bankservice.services;

import com.sep.bankservice.dto.requests.CardPaymentRequest;
import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.entities.Card;
import com.sep.bankservice.enums.BankTransactionStatus;
import com.sep.bankservice.repositories.BankAccountRepository;
import com.sep.bankservice.repositories.BankTransactionRepository;
import com.sep.bankservice.repositories.CardRepository;
import com.sep.bankservice.utils.CardValidator;
import com.sep.bankservice.utils.PanHasher;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Optional;

@Service
@RequiredArgsConstructor
public class CardPaymentService {

    private final BankTransactionRepository transactionRepository;
    private final CardRepository cardRepository;
    private final BankAccountRepository accountRepository;
    private final TransactionStatusService statusService;
    private final PanHasher panHasher;

    @Transactional
    public boolean pay(String paymentId, CardPaymentRequest request) {
        BankTransaction transaction = transactionRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));

        String pan = request.pan() == null ? "" : request.pan().replaceAll("\\s", "");
        Optional<LocalDate> expiry = CardValidator.parseExpiry(request.expiry());

        if (!isFormValid(pan, expiry, request)) {
            return false;
        }

        int claimed = transactionRepository.claimAttempt(paymentId, BankTransactionStatus.CREATED, Instant.now());
        if (claimed == 0) {
            return true;
        }

        Optional<Card> found = cardRepository.findByPanHash(panHasher.hashPan(pan));
        if (found.isEmpty()) {
            decline(transaction, "CARD_NOT_FOUND");
            return true;
        }
        Card card = found.get();

        transactionRepository.attachPayer(transaction.getId(), card.getAccount(), card, Instant.now());

        if (!areCardDetailsCorrect(card, pan, expiry.get(), request)) {
            decline(transaction, "CARD_DETAILS_INVALID");
            return true;
        }

        int reserved = accountRepository.reserve(
                card.getAccount().getId(), transaction.getAmount(), transaction.getCurrency());
        if (reserved == 0) {
            decline(transaction, "INSUFFICIENT_FUNDS");
            return true;
        }

        boolean changed = statusService.transition(transaction.getId(),
                BankTransactionStatus.CREATED, BankTransactionStatus.RESERVED, "CARD_RESERVED");
        if (!changed) {
            throw new IllegalStateException("Transaction changed during payment");
        }
        return true;
    }

    private boolean isFormValid(String pan, Optional<LocalDate> expiry, CardPaymentRequest request) {
        return CardValidator.isValidPan(pan)
                && expiry.isPresent()
                && request.cvv() != null && request.cvv().matches("\\d{3}")
                && request.cardHolderName() != null && !request.cardHolderName().isBlank();
    }

    private boolean areCardDetailsCorrect(Card card, String pan, LocalDate enteredExpiry, CardPaymentRequest request) {
        return card.getExpiryDate().equals(enteredExpiry)
                && !CardValidator.isExpired(card.getExpiryDate())
                && panHasher.cvvMatches(pan, card.getExpiryDate(), request.cvv())
                && card.getCardHolderName().trim().equalsIgnoreCase(request.cardHolderName().trim());
    }

    private void decline(BankTransaction transaction, String reason) {
        statusService.transition(transaction.getId(),
                BankTransactionStatus.CREATED, BankTransactionStatus.FAILED, reason);
    }
}