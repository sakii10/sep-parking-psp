package com.sep.pspservice.entities;

import com.sep.pspservice.enums.CallbackStatus;
import com.sep.pspservice.enums.PspTransactionStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name = "psp_transaction")
@Getter
@Setter
@NoArgsConstructor
public class PspTransaction {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "merchant_id", nullable = false)
    private Merchant merchant;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "payment_method_id")
    private PaymentMethod paymentMethod;

    @Column(name = "merchant_order_id", nullable = false, length = 64)
    private String merchantOrderId;

    @Column(name = "merchant_timestamp", nullable = false)
    private Instant merchantTimestamp;

    @Column(name = "amount", nullable = false, precision = 19, scale = 4)
    private BigDecimal amount;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private PspTransactionStatus status = PspTransactionStatus.CREATED;

    @Column(name = "stan", length = 32)
    private String stan;

    @Column(name = "psp_timestamp")
    private Instant pspTimestamp;

    @Column(name = "payment_id", length = 64)
    private String paymentId;

    @Column(name = "payment_url", length = 512)
    private String paymentUrl;

    @Column(name = "payment_url_expires_at")
    private Instant paymentUrlExpiresAt;

    @Column(name = "global_transaction_id", length = 64)
    private String globalTransactionId;

    @Column(name = "acquirer_timestamp")
    private Instant acquirerTimestamp;

    @Enumerated(EnumType.STRING)
    @Column(name = "callback_status", nullable = false, length = 20)
    private CallbackStatus callbackStatus = CallbackStatus.PENDING;

    @Column(name = "callback_attempts", nullable = false)
    private int callbackAttempts = 0;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "callback_delivered_at")
    private Instant callbackDeliveredAt;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @CreationTimestamp
    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @UpdateTimestamp
    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;
}