package com.sep.parkingservice.entities;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.type.SqlTypes;

import java.time.LocalTime;
import java.util.UUID;

@Entity
@Table(name = "parking_zone")
@Getter
@Setter
@NoArgsConstructor
public class ParkingZone {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private UUID id;

    @Column(name = "name", nullable = false)
    private String name;

    @Column(name = "location", nullable = false)
    private String location;

    @Column(name = "min_duration_minutes", nullable = false)
    private int minDurationMinutes;

    @Column(name = "max_duration_minutes", nullable = false)
    private int maxDurationMinutes;

    @Column(name = "duration_step_minutes", nullable = false)
    private int durationStepMinutes;

    @Column(name = "extension_allowed", nullable = false)
    private boolean extensionAllowed = true;

    @Column(name = "max_extensions", nullable = false)
    private int maxExtensions;

    @Column(name = "charge_days", nullable = false, length = 50)
    private String chargeDays;

    @Column(name = "charge_start_time", nullable = false)
    private LocalTime chargeStartTime;

    @Column(name = "charge_end_time", nullable = false)
    private LocalTime chargeEndTime;

    @JdbcTypeCode(SqlTypes.CHAR)
    @Column(name = "currency", nullable = false, length = 3)
    private String currency;

    @Column(name = "active", nullable = false)
    private boolean active = true;
}