package com.sep.parkingservice.services;

import com.sep.parkingservice.entities.ParkingOrder;
import com.sep.parkingservice.entities.ParkingOrderStatusHistory;
import com.sep.parkingservice.enums.OrderStatus;
import com.sep.parkingservice.repositories.ParkingOrderRepository;
import com.sep.parkingservice.repositories.ParkingOrderStatusHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class OrderStatusService {

    private final ParkingOrderRepository orderRepository;
    private final ParkingOrderStatusHistoryRepository historyRepository;

    @Transactional
    public boolean transition(UUID orderId, OrderStatus expected, OrderStatus next, String reason) {
        if (!expected.canTransitionTo(next)) {
            throw new IllegalStateException("Illegal transition " + expected + " -> " + next);
        }
        int updated = orderRepository.transition(orderId, expected, next, Instant.now());
        if (updated == 0) {
            return false;
        }
        logStatus(orderRepository.getReferenceById(orderId), expected, next, reason);
        return true;
    }

    @Transactional
    public void logStatus(ParkingOrder order, OrderStatus oldStatus, OrderStatus newStatus, String reason) {
        ParkingOrderStatusHistory history = new ParkingOrderStatusHistory();
        history.setOrder(order);
        history.setOldStatus(oldStatus);
        history.setNewStatus(newStatus);
        history.setReason(reason);
        historyRepository.save(history);
    }
}