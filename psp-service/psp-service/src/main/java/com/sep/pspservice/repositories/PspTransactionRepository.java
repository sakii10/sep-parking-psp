package com.sep.pspservice.repositories;

import com.sep.pspservice.entities.PaymentMethod;
import com.sep.pspservice.entities.PspTransaction;
import com.sep.pspservice.enums.CallbackStatus;
import com.sep.pspservice.enums.PspTransactionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface PspTransactionRepository extends JpaRepository<PspTransaction, UUID> {

    Optional<PspTransaction> findByMerchant_MerchantIdAndMerchantOrderId(String merchantId, String merchantOrderId);

    Optional<PspTransaction> findByPaymentId(String paymentId);

    List<PspTransaction> findByStatusInAndExpiresAtBefore(Collection<PspTransactionStatus> statuses, Instant now);

    List<PspTransaction> findByStatusAndUpdatedAtBefore(PspTransactionStatus status, Instant before);

    @Query("""
            SELECT t FROM PspTransaction t
            JOIN FETCH t.merchant
            WHERE t.callbackStatus = :callbackStatus
              AND t.nextRetryAt <= :now
            """)
    List<PspTransaction> findDueCallbacks(@Param("callbackStatus") CallbackStatus callbackStatus,
                                          @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE PspTransaction t
            SET t.status = :next,
                t.updatedAt = :now
            WHERE t.id = :id
              AND t.status = :expected
            """)
    int transition(@Param("id") UUID id,
                   @Param("expected") PspTransactionStatus expected,
                   @Param("next") PspTransactionStatus next,
                   @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE PspTransaction t
            SET t.paymentMethod = :method,
                t.stan = :stan,
                t.pspTimestamp = :pspTimestamp,
                t.paymentId = :paymentId,
                t.paymentUrl = :paymentUrl,
                t.paymentUrlExpiresAt = :paymentUrlExpiresAt,
                t.updatedAt = :now
            WHERE t.id = :id
              AND t.status = :expected
            """)
    int attachPayment(@Param("id") UUID id,
                      @Param("expected") PspTransactionStatus expected,
                      @Param("method") PaymentMethod method,
                      @Param("stan") String stan,
                      @Param("pspTimestamp") Instant pspTimestamp,
                      @Param("paymentId") String paymentId,
                      @Param("paymentUrl") String paymentUrl,
                      @Param("paymentUrlExpiresAt") Instant paymentUrlExpiresAt,
                      @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE PspTransaction t
            SET t.globalTransactionId = :globalTransactionId,
                t.acquirerTimestamp = :acquirerTimestamp,
                t.updatedAt = :now
            WHERE t.id = :id
            """)
    int attachBankResult(@Param("id") UUID id,
                         @Param("globalTransactionId") String globalTransactionId,
                         @Param("acquirerTimestamp") Instant acquirerTimestamp,
                         @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE PspTransaction t
            SET t.nextRetryAt = :at,
                t.updatedAt = :now
            WHERE t.id = :id
              AND t.callbackStatus = com.sep.pspservice.enums.CallbackStatus.PENDING
            """)
    int scheduleCallback(@Param("id") UUID id,
                         @Param("at") Instant at,
                         @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE PspTransaction t
            SET t.callbackAttempts = t.callbackAttempts + 1,
                t.nextRetryAt = :next,
                t.updatedAt = :now
            WHERE t.id = :id
              AND t.callbackStatus = com.sep.pspservice.enums.CallbackStatus.PENDING
            """)
    int recordCallbackAttempt(@Param("id") UUID id,
                              @Param("next") Instant next,
                              @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE PspTransaction t
            SET t.callbackStatus = com.sep.pspservice.enums.CallbackStatus.DELIVERED,
                t.callbackDeliveredAt = :now,
                t.nextRetryAt = null,
                t.updatedAt = :now
            WHERE t.id = :id
              AND t.callbackStatus = com.sep.pspservice.enums.CallbackStatus.PENDING
            """)
    int markCallbackDelivered(@Param("id") UUID id,
                              @Param("now") Instant now);


}