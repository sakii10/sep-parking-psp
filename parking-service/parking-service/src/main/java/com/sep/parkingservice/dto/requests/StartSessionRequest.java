package com.sep.parkingservice.dto.requests;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;

import java.math.BigDecimal;
import java.util.UUID;

public record StartSessionRequest(@NotNull UUID vehicleId,
                                  @NotNull UUID zoneId,
                                  @Positive int durationMinutes,
                                  BigDecimal expectedAmount) {
}