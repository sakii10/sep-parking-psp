package com.sep.parkingservice.repositories;

import com.sep.parkingservice.entities.ParkingOrder;
import com.sep.parkingservice.enums.OrderStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ParkingOrderRepository extends JpaRepository<ParkingOrder, UUID> {

    Optional<ParkingOrder> findByMerchantOrderId(String merchantOrderId);

    List<ParkingOrder> findByStatusInAndExpiresAtBefore(Collection<OrderStatus> statuses, Instant now);

    @Modifying
    @Query("""
            UPDATE ParkingOrder o
            SET o.status = :next,
                o.updatedAt = :now
            WHERE o.id = :id
              AND o.status = :expected
            """)
    int transition(@Param("id") UUID id,
                   @Param("expected") OrderStatus expected,
                   @Param("next") OrderStatus next,
                   @Param("now") Instant now);

    @Modifying
    @Query("""
            UPDATE ParkingOrder o
            SET o.globalTransactionId = :globalTransactionId,
                o.paidAt = :paidAt,
                o.updatedAt = :now
            WHERE o.id = :id
            """)
    int markPaid(@Param("id") UUID id,
                 @Param("globalTransactionId") String globalTransactionId,
                 @Param("paidAt") Instant paidAt,
                 @Param("now") Instant now);
}