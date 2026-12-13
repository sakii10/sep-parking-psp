package com.sep.parkingservice.repositories;

import com.sep.parkingservice.entities.ParkingZone;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ParkingZoneRepository extends JpaRepository<ParkingZone, UUID> {

    List<ParkingZone> findByActiveTrueOrderByNameAsc();
}