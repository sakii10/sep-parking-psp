package com.sep.pspservice.repositories;

import com.sep.pspservice.entities.TransactionStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface TransactionStatusHistoryRepository extends JpaRepository<TransactionStatusHistory, UUID> {

    List<TransactionStatusHistory> findByTransaction_IdOrderByChangedAtAsc(UUID transactionId);
}