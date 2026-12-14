package com.sep.parkingservice.repositories;

import com.sep.parkingservice.entities.Vehicle;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VehicleRepository extends JpaRepository<Vehicle, UUID> {

    List<Vehicle> findByUser_IdAndActiveTrueOrderByPlateNumberAsc(UUID userId);

    Optional<Vehicle> findByIdAndUser_Id(UUID id, UUID userId);

    boolean existsByUser_IdAndPlateNumber(UUID userId, String plateNumber);

    Optional<Vehicle> findByUser_IdAndPlateNumber(UUID userId, String plateNumber);
}