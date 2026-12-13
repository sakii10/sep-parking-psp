package com.sep.parkingservice.repositories;

import com.sep.parkingservice.entities.ZonePrice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.UUID;

public interface ZonePriceRepository extends JpaRepository<ZonePrice, UUID> {

    List<ZonePrice> findByZone_IdOrderByValidFromTimeAsc(UUID zoneId);
}