package com.sep.bankservice.repositories;

import com.sep.bankservice.entities.Card;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface CardRepository extends JpaRepository<Card, UUID> {

    Optional<Card> findByPanHash(String panHash);
}