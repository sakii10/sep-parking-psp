package com.sep.bankservice.repositories;

import com.sep.bankservice.entities.BankAccount;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.Optional;
import java.util.UUID;

public interface BankAccountRepository extends JpaRepository<BankAccount, UUID> {

    Optional<BankAccount> findByAccountNumber(String accountNumber);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE BankAccount a
            SET a.reserved = a.reserved + :amount
            WHERE a.id = :id
              AND a.currency = :currency
              AND (a.balance - a.reserved) >= :amount
            """)
    int reserve(@Param("id") UUID id,
                @Param("amount") BigDecimal amount,
                @Param("currency") String currency);

    @Modifying(flushAutomatically = true, clearAutomatically = true)
    @Query("""
            UPDATE BankAccount a
            SET a.reserved = a.reserved - :amount
            WHERE a.id = :id
              AND a.reserved >= :amount
            """)
    int release(@Param("id") UUID id,
                @Param("amount") BigDecimal amount);
}