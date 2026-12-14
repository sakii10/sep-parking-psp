package com.sep.parkingservice.services;

import com.sep.parkingservice.entities.ParkingOrder;
import com.sep.parkingservice.entities.ParkingSession;
import com.sep.parkingservice.enums.OrderStatus;
import com.sep.parkingservice.enums.SessionStatus;
import com.sep.parkingservice.repositories.ParkingOrderRepository;
import com.sep.parkingservice.repositories.ParkingSessionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SessionQueryService {

    private final ParkingSessionRepository sessionRepository;
    private final ParkingOrderRepository orderRepository;

    @Value("${parking.time-zone:Europe/Belgrade}")
    private String timeZone;

    @Transactional(readOnly = true)
    public List<SessionView> activeSessions(UUID userId) {
        return sessionRepository.findByUserAndStatusWithZone(userId, SessionStatus.ACTIVE).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<SessionView> allSessions(UUID userId) {
        return sessionRepository.findAllByUserWithZone(userId).stream()
                .map(this::toView)
                .toList();
    }

    @Transactional(readOnly = true)
    public OrderView orderView(UUID userId, String merchantOrderId) {
        ParkingOrder order = orderRepository.findByMerchantOrderId(merchantOrderId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found"));
        ParkingSession session = order.getSession();
        if (!session.getUser().getId().equals(userId)) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found");
        }
        return new OrderView(
                order.getMerchantOrderId(),
                outcome(order.getStatus(), session.getStatus()),
                session.getZone().getName(),
                session.getPlateNumber(),
                order.getAmount(),
                order.getCurrency(),
                format(session.getStartTime()),
                format(session.getEndTime()));
    }

    private SessionView toView(ParkingSession session) {
        long remaining = 0;
        if (session.getStatus() == SessionStatus.ACTIVE && session.getEndTime() != null) {
            remaining = Math.max(0, Duration.between(Instant.now(), session.getEndTime()).toMinutes());
        }
        return new SessionView(
                session.getId(),
                session.getZone().getName(),
                session.getPlateNumber(),
                session.getStatus(),
                format(session.getStartTime()),
                format(session.getEndTime()),
                session.getTotalAmount(),
                session.getCurrency(),
                remaining);
    }

    private String outcome(OrderStatus orderStatus, SessionStatus sessionStatus) {
        return switch (orderStatus) {
            case PAID -> sessionStatus == SessionStatus.ACTIVE || sessionStatus == SessionStatus.EXPIRED
                    ? "SUCCESS" : "PAID_NOT_ACTIVE";
            case CREATED, PENDING -> "WAITING";
            case FAILED, EXPIRED -> "FAILED";
            case REFUND_PENDING, REFUNDED -> "REFUND";
        };
    }

    private String format(Instant instant) {
        if (instant == null) {
            return "-";
        }
        return DateTimeFormatter.ofPattern("dd.MM.yyyy HH:mm").withZone(ZoneId.of(timeZone)).format(instant);
    }

    public record SessionView(UUID id,
                              String zoneName,
                              String plateNumber,
                              SessionStatus status,
                              String start,
                              String end,
                              BigDecimal amount,
                              String currency,
                              long remainingMinutes) {
    }

    public record OrderView(String merchantOrderId,
                            String outcome,
                            String zoneName,
                            String plateNumber,
                            BigDecimal amount,
                            String currency,
                            String start,
                            String end) {
    }
}