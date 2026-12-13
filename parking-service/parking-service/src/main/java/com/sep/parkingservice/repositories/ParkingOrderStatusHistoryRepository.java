package com.sep.parkingservice.repositories;

import com.sep.parkingservice.entities.ParkingOrderStatusHistory;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ParkingOrderStatusHistoryRepository extends JpaRepository<ParkingOrderStatusHistory, UUID> {

    List<ParkingOrderStatusHistory> findByOrder_IdOrderByChangedAtAsc(UUID orderId);
}