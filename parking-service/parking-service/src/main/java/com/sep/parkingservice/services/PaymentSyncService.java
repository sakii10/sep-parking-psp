package com.sep.parkingservice.services;

import com.sep.parkingservice.clients.PspClient;
import com.sep.parkingservice.clients.PspClient.PspStatusResponse;
import com.sep.parkingservice.entities.ParkingOrder;
import com.sep.parkingservice.entities.ParkingSession;
import com.sep.parkingservice.enums.OrderStatus;
import com.sep.parkingservice.enums.SessionStatus;
import com.sep.parkingservice.repositories.ParkingOrderRepository;
import com.sep.parkingservice.repositories.ParkingSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.time.Duration;
import java.time.Instant;

@Slf4j
@Service
@RequiredArgsConstructor
public class PaymentSyncService {

    private final ParkingOrderRepository orderRepository;
    private final ParkingSessionRepository sessionRepository;
    private final OrderStatusService orderStatusService;
    private final PspClient pspClient;
    private final TransactionTemplate transactionTemplate;

    public void sync(String merchantOrderId) {
        OrderStatus current = transactionTemplate.execute(status -> orderRepository
                .findByMerchantOrderId(merchantOrderId)
                .map(ParkingOrder::getStatus)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Order not found")));

        if (current != OrderStatus.PENDING) {
            return;
        }

        PspStatusResponse psp;
        try {
            psp = pspClient.getStatus(merchantOrderId);
        } catch (RuntimeException e) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment service is not available");
        }
        if (psp == null) {
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Empty payment service response");
        }

        transactionTemplate.executeWithoutResult(status -> apply(merchantOrderId, psp));
    }

    private void apply(String merchantOrderId, PspStatusResponse psp) {
        ParkingOrder order = orderRepository.findByMerchantOrderId(merchantOrderId).orElseThrow();
        if (order.getStatus() != OrderStatus.PENDING) {
            return;
        }

        boolean sameAmount = order.getAmount().compareTo(psp.amount()) == 0;
        boolean sameCurrency = order.getCurrency().equals(psp.currency());
        if (!sameAmount || !sameCurrency) {
            log.error("Amount mismatch for order {}", merchantOrderId);
            return;
        }

        switch (psp.status()) {
            case "SUCCESS" -> activate(order, psp);
            case "FAILED", "ERROR" -> close(order, OrderStatus.FAILED, "PSP_" + psp.status());
            case "EXPIRED" -> close(order, OrderStatus.EXPIRED, "PSP_EXPIRED");
            default -> {
            }
        }
    }

    private void activate(ParkingOrder order, PspStatusResponse psp) {
        boolean paid = orderStatusService.transition(order.getId(), OrderStatus.PENDING, OrderStatus.PAID, "PSP_SUCCESS");
        if (!paid) {
            return;
        }
        Instant now = Instant.now();
        orderRepository.markPaid(order.getId(), psp.globalTransactionId(), now, now);

        ParkingSession session = order.getSession();
        boolean duplicate = sessionRepository.existsByVehicle_IdAndZone_IdAndStatus(
                session.getVehicle().getId(), session.getZone().getId(), SessionStatus.ACTIVE);
        if (duplicate) {
            log.warn("Order {} paid but vehicle already has an active session", order.getMerchantOrderId());
            return;
        }

        int activated = sessionRepository.activate(session.getId(), SessionStatus.PENDING_PAYMENT, SessionStatus.ACTIVE,
                now, now.plus(Duration.ofMinutes(order.getDurationMinutes())));
        if (activated == 0) {
            log.warn("Order {} paid but session {} was not activated", order.getMerchantOrderId(), session.getId());
        }
    }

    private void close(ParkingOrder order, OrderStatus next, String reason) {
        boolean changed = orderStatusService.transition(order.getId(), OrderStatus.PENDING, next, reason);
        if (changed) {
            sessionRepository.transition(order.getSession().getId(), SessionStatus.PENDING_PAYMENT, SessionStatus.CANCELLED);
        }
    }
}