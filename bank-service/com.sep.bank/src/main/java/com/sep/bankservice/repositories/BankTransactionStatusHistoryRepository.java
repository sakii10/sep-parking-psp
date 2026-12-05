package com.sep.bankservice.repositories;

import com.sep.bankservice.entities.BankTransactionStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface BankTransactionStatusHistoryRepository extends JpaRepository<BankTransactionStatusHistory, UUID> {

    List<BankTransactionStatusHistory> findByTransaction_IdOrderByChangedAtAsc(UUID transactionId);
}