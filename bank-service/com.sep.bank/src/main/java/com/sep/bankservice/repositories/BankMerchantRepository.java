package com.sep.bankservice.repositories;

import com.sep.bankservice.entities.BankMerchant;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface BankMerchantRepository extends JpaRepository<BankMerchant, UUID> {

    Optional<BankMerchant> findByBankMerchantId(String bankMerchantId);
}