package com.sep.parkingservice.services;

import com.sep.parkingservice.clients.PspClient;
import com.sep.parkingservice.clients.PspClient.PspInitResponse;
import com.sep.parkingservice.dto.requests.StartSessionRequest;
import com.sep.parkingservice.entities.ParkingOrder;
import com.sep.parkingservice.entities.ParkingSession;
import com.sep.parkingservice.entities.ParkingZone;
import com.sep.parkingservice.entities.Vehicle;
import com.sep.parkingservice.enums.OrderStatus;
import com.sep.parkingservice.enums.SessionStatus;
import com.sep.parkingservice.repositories.AppUserRepository;
import com.sep.parkingservice.repositories.ParkingOrderRepository;
import com.sep.parkingservice.repositories.ParkingSessionRepository;
import com.sep.parkingservice.repositories.ParkingZoneRepository;
import com.sep.parkingservice.repositories.VehicleRepository;
import com.sep.parkingservice.services.PriceCalculationService.PriceQuote;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class SessionService {

    private final AppUserRepository userRepository;
    private final VehicleRepository vehicleRepository;
    private final ParkingZoneRepository zoneRepository;
    private final ParkingSessionRepository sessionRepository;
    private final ParkingOrderRepository orderRepository;
    private final PriceCalculationService priceCalculationService;
    private final OrderStatusService orderStatusService;
    private final PspClient pspClient;
    private final TransactionTemplate transactionTemplate;

    @Value("${parking.order-ttl}")
    private Duration orderTtl;

    public SessionQuote quote(UUID userId, StartSessionRequest request) {
        Vehicle vehicle = loadVehicle(userId, request.vehicleId());
        ParkingZone zone = loadZone(request.zoneId());
        ensureNoActiveSession(vehicle, zone);

        PriceQuote quote = priceCalculationService.quote(zone, request.durationMinutes(), Instant.now());
        return new SessionQuote(zone.getId(), vehicle.getId(), zone.getName(), vehicle.getPlateNumber(),
                request.durationMinutes(), quote.amount(), quote.currency());
    }

    public String startSession(UUID userId, StartSessionRequest request) {
        PreparedOrder prepared = transactionTemplate.execute(status -> prepare(userId, request));

        PspInitResponse pspResponse;
        try {
            pspResponse = pspClient.initTransaction(
                    prepared.merchantOrderId(),
                    prepared.merchantTimestamp(),
                    prepared.amount(),
                    prepared.currency());
            if (pspResponse == null || pspResponse.redirectUrl() == null) {
                throw new IllegalStateException("Empty PSP response");
            }
        } catch (RuntimeException e) {
            transactionTemplate.executeWithoutResult(status -> cancel(prepared));
            throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Payment service is not available");
        }

        transactionTemplate.executeWithoutResult(status -> orderStatusService.transition(
                prepared.orderId(), OrderStatus.CREATED, OrderStatus.PENDING, "PSP_TRANSACTION_CREATED"));
        return pspResponse.redirectUrl();
    }

    private PreparedOrder prepare(UUID userId, StartSessionRequest request) {
        Vehicle vehicle = loadVehicle(userId, request.vehicleId());
        ParkingZone zone = loadZone(request.zoneId());
        ensureNoActiveSession(vehicle, zone);

        Instant now = Instant.now().truncatedTo(ChronoUnit.MILLIS);
        PriceQuote quote = priceCalculationService.quote(zone, request.durationMinutes(), now);
        if (request.expectedAmount() != null && request.expectedAmount().compareTo(quote.amount()) != 0) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "The price has changed. Please review it and confirm again.");
        }

        ParkingSession session = new ParkingSession();
        session.setUser(userRepository.getReferenceById(userId));
        session.setVehicle(vehicle);
        session.setZone(zone);
        session.setPlateNumber(vehicle.getPlateNumber());
        session.setCurrency(quote.currency());
        session.setTotalAmount(quote.amount());
        ParkingSession savedSession = sessionRepository.save(session);

        ParkingOrder order = new ParkingOrder();
        order.setSession(savedSession);
        order.setMerchantOrderId("PRK-" + UUID.randomUUID().toString().replace("-", ""));
        order.setMerchantTimestamp(now);
        order.setDurationMinutes(request.durationMinutes());
        order.setAmount(quote.amount());
        order.setCurrency(quote.currency());
        order.setExpiresAt(now.plus(orderTtl));
        ParkingOrder savedOrder = orderRepository.save(order);

        orderStatusService.logStatus(savedOrder, null, OrderStatus.CREATED, "ORDER_CREATED");

        return new PreparedOrder(savedOrder.getId(), savedSession.getId(), savedOrder.getMerchantOrderId(),
                now, quote.amount(), quote.currency());
    }

    private void cancel(PreparedOrder prepared) {
        orderStatusService.transition(prepared.orderId(), OrderStatus.CREATED, OrderStatus.FAILED, "PSP_INIT_FAILED");
        sessionRepository.transition(prepared.sessionId(), SessionStatus.PENDING_PAYMENT, SessionStatus.CANCELLED);
    }

    private Vehicle loadVehicle(UUID userId, UUID vehicleId) {
        return vehicleRepository.findByIdAndUser_Id(vehicleId, userId)
                .filter(Vehicle::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
    }

    private ParkingZone loadZone(UUID zoneId) {
        return zoneRepository.findById(zoneId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Zone not found"));
    }

    private void ensureNoActiveSession(Vehicle vehicle, ParkingZone zone) {
        if (sessionRepository.existsByVehicle_IdAndZone_IdAndStatus(vehicle.getId(), zone.getId(), SessionStatus.ACTIVE)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT,
                    "This vehicle already has an active session in this zone.");
        }
    }

    public record SessionQuote(UUID zoneId,
                               UUID vehicleId,
                               String zoneName,
                               String plateNumber,
                               int durationMinutes,
                               BigDecimal amount,
                               String currency) {
    }

    private record PreparedOrder(UUID orderId,
                                 UUID sessionId,
                                 String merchantOrderId,
                                 Instant merchantTimestamp,
                                 BigDecimal amount,
                                 String currency) {
    }
}