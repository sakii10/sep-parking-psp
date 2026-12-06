package com.sep.bankservice.repositories;

import com.sep.bankservice.entities.BankAccount;
import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.entities.Card;
import com.sep.bankservice.enums.BankTransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface BankTransactionRepository extends JpaRepository<BankTransaction, UUID> {

    Optional<BankTransaction> findByPaymentId(String paymentId);

    Optional<BankTransaction> findByBankMerchant_BankMerchantIdAndStanAndPspTimestamp(
            String bankMerchantId, String stan, Instant pspTimestamp);

    List<BankTransaction> findByStatusAndPaymentUrlExpiresAtBefore(
            BankTransactionStatus status, Instant now);

    @Modifying
    @Query("""
            UPDATE BankTransaction t
            SET t.attemptUsed = true,
                t.updatedAt = :now
            WHERE t.paymentId = :paymentId
              AND t.attemptUsed = false
              AND t.status = :status
              AND t.paymentUrlExpiresAt > :now
            """)
    int claimAttempt(@Param("paymentId") String paymentId,
                     @Param("status") BankTransactionStatus status,
                     @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE BankTransaction t
            SET t.status = :next,
                t.acquirerTimestamp = :now,
                t.updatedAt = :now
            WHERE t.id = :id
              AND t.status = :expected
            """)
    int transition(@Param("id") UUID id,
                   @Param("expected") BankTransactionStatus expected,
                   @Param("next") BankTransactionStatus next,
                   @Param("now") Instant now);

    @Modifying
    @Query("""
        UPDATE BankTransaction t
        SET t.payerAccount = :account,
            t.card = :card,
            t.updatedAt = :now
        WHERE t.id = :id
        """)
    int attachPayer(@Param("id") UUID id,
                    @Param("account") BankAccount account,
                    @Param("card") Card card,
                    @Param("now") Instant now);
}