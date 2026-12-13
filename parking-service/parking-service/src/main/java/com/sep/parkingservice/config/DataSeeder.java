package com.sep.parkingservice.config;

import com.sep.parkingservice.entities.ParkingZone;
import com.sep.parkingservice.entities.ZonePrice;
import com.sep.parkingservice.repositories.ParkingZoneRepository;
import com.sep.parkingservice.repositories.ZonePriceRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalTime;

@Slf4j
@Component
@RequiredArgsConstructor
@ConditionalOnProperty(name = "parking.seed.enabled", havingValue = "true")
public class DataSeeder implements CommandLineRunner {

    private final ParkingZoneRepository zoneRepository;
    private final ZonePriceRepository zonePriceRepository;

    @Override
    @Transactional
    public void run(String... args) {
        if (zoneRepository.count() > 0) {
            return;
        }

        ParkingZone center = createZone("Zona 1 - Centar", "Centar grada", 30, 240, 30, "MON-SAT",
                LocalTime.of(7, 0), LocalTime.of(21, 0), 2);
        createPrice(center, LocalTime.of(7, 0), LocalTime.of(15, 0), 30, "50");
        createPrice(center, LocalTime.of(15, 0), LocalTime.of(21, 0), 30, "80");

        ParkingZone outskirts = createZone("Zona 2 - Okolina", "Šira okolina centra", 60, 480, 60, "MON-FRI",
                LocalTime.of(8, 0), LocalTime.of(20, 0), 1);
        createPrice(outskirts, LocalTime.of(8, 0), LocalTime.of(20, 0), 60, "30");

        ParkingZone test = createZone("Test zona (svaki dan)", "Samo za testiranje", 30, 120, 30, "MON-SUN",
                LocalTime.of(0, 0), LocalTime.of(23, 59), 2);
        createPrice(test, LocalTime.of(0, 0), LocalTime.of(23, 59), 30, "50");

        log.info("Seeded {} parking zones", zoneRepository.count());
    }

    private ParkingZone createZone(String name, String location, int min, int max, int step, String days,
                                   LocalTime start, LocalTime end, int maxExtensions) {
        ParkingZone zone = new ParkingZone();
        zone.setName(name);
        zone.setLocation(location);
        zone.setMinDurationMinutes(min);
        zone.setMaxDurationMinutes(max);
        zone.setDurationStepMinutes(step);
        zone.setExtensionAllowed(true);
        zone.setMaxExtensions(maxExtensions);
        zone.setChargeDays(days);
        zone.setChargeStartTime(start);
        zone.setChargeEndTime(end);
        zone.setCurrency("RSD");
        return zoneRepository.save(zone);
    }

    private void createPrice(ParkingZone zone, LocalTime from, LocalTime to, int unitMinutes, String price) {
        ZonePrice zonePrice = new ZonePrice();
        zonePrice.setZone(zone);
        zonePrice.setValidFromTime(from);
        zonePrice.setValidToTime(to);
        zonePrice.setUnitMinutes(unitMinutes);
        zonePrice.setPricePerUnit(new BigDecimal(price));
        zonePriceRepository.save(zonePrice);
    }
}