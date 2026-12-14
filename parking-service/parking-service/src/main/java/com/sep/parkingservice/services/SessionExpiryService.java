package com.sep.parkingservice.services;

import com.sep.parkingservice.enums.SessionStatus;
import com.sep.parkingservice.repositories.ParkingSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.time.Instant;

@Service
@RequiredArgsConstructor
public class SessionExpiryService {

    private final ParkingSessionRepository sessionRepository;
    private final TransactionTemplate transactionTemplate;

    @Scheduled(fixedDelay = 60000)
    public void expireEndedSessions() {
        transactionTemplate.executeWithoutResult(status ->
                sessionRepository.expireEnded(SessionStatus.ACTIVE, SessionStatus.EXPIRED, Instant.now()));
    }
}