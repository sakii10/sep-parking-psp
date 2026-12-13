package com.sep.parkingservice.services;

import com.sep.parkingservice.entities.ParkingZone;
import com.sep.parkingservice.entities.ZonePrice;
import com.sep.parkingservice.repositories.ZonePriceRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;

@Service
@RequiredArgsConstructor
public class PriceCalculationService {

    private final ZonePriceRepository zonePriceRepository;

    @Value("${parking.time-zone:Europe/Belgrade}")
    private String timeZone;

    public PriceQuote quote(ParkingZone zone, int durationMinutes, Instant at) {
        if (!zone.isActive()) {
            throw rejected("This parking zone is not active");
        }
        validateDuration(zone, durationMinutes);

        ZonedDateTime local = at.atZone(ZoneId.of(timeZone));
        validateChargeTime(zone, local);

        ZonePrice price = findPrice(zone, local.toLocalTime());
        long units = (durationMinutes + price.getUnitMinutes() - 1) / price.getUnitMinutes();
        BigDecimal amount = price.getPricePerUnit()
                .multiply(BigDecimal.valueOf(units))
                .setScale(2, RoundingMode.HALF_UP);
        if (amount.signum() <= 0) {
            throw rejected("Parking is free for the selected time");
        }
        return new PriceQuote(amount, zone.getCurrency());
    }

    private void validateDuration(ParkingZone zone, int durationMinutes) {
        if (durationMinutes < zone.getMinDurationMinutes()) {
            throw rejected("Minimum duration is " + zone.getMinDurationMinutes() + " minutes");
        }
        if (durationMinutes > zone.getMaxDurationMinutes()) {
            throw rejected("Maximum duration is " + zone.getMaxDurationMinutes() + " minutes");
        }
        if (durationMinutes % zone.getDurationStepMinutes() != 0) {
            throw rejected("Duration must be a multiple of " + zone.getDurationStepMinutes() + " minutes");
        }
    }

    private void validateChargeTime(ParkingZone zone, ZonedDateTime local) {
        LocalTime time = local.toLocalTime();
        boolean chargeDay = isChargeDay(zone.getChargeDays(), local.getDayOfWeek());
        boolean chargeHours = !time.isBefore(zone.getChargeStartTime()) && time.isBefore(zone.getChargeEndTime());
        if (!chargeDay || !chargeHours) {
            throw rejected("Parking in this zone is free outside charging hours");
        }
    }

    private ZonePrice findPrice(ParkingZone zone, LocalTime time) {
        return zonePriceRepository.findByZone_IdOrderByValidFromTimeAsc(zone.getId()).stream()
                .filter(p -> !time.isBefore(p.getValidFromTime()) && time.isBefore(p.getValidToTime()))
                .findFirst()
                .orElseThrow(() -> rejected("No price is defined for the selected time"));
    }

    private boolean isChargeDay(String chargeDays, DayOfWeek day) {
        String value = chargeDays.trim().toUpperCase();
        if (value.contains("-")) {
            String[] parts = value.split("-");
            int from = dayOf(parts[0]).getValue();
            int to = dayOf(parts[1]).getValue();
            int current = day.getValue();
            return from <= to ? current >= from && current <= to : current >= from || current <= to;
        }
        for (String part : value.split(",")) {
            if (dayOf(part) == day) {
                return true;
            }
        }
        return false;
    }

    private DayOfWeek dayOf(String code) {
        String trimmed = code.trim();
        for (DayOfWeek day : DayOfWeek.values()) {
            if (day.name().startsWith(trimmed)) {
                return day;
            }
        }
        throw new IllegalStateException("Invalid charge day: " + code);
    }

    private ResponseStatusException rejected(String message) {
        return new ResponseStatusException(HttpStatus.BAD_REQUEST, message);
    }

    public record PriceQuote(BigDecimal amount, String currency) {
    }
}