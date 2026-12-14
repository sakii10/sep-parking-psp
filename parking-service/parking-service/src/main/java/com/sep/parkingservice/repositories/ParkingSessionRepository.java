package com.sep.parkingservice.repositories;

import com.sep.parkingservice.entities.ParkingSession;
import com.sep.parkingservice.enums.SessionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface ParkingSessionRepository extends JpaRepository<ParkingSession, UUID> {

    @Query("""
            SELECT s FROM ParkingSession s
            JOIN FETCH s.zone
            WHERE s.user.id = :userId
            ORDER BY s.createdAt DESC
            """)
    List<ParkingSession> findAllByUserWithZone(@Param("userId") UUID userId);

    @Query("""
            SELECT s FROM ParkingSession s
            JOIN FETCH s.zone
            WHERE s.user.id = :userId
              AND s.status = :status
            ORDER BY s.endTime ASC
            """)
    List<ParkingSession> findByUserAndStatusWithZone(@Param("userId") UUID userId,
                                                     @Param("status") SessionStatus status);

    Optional<ParkingSession> findByIdAndUser_Id(UUID id, UUID userId);

    boolean existsByVehicle_IdAndZone_IdAndStatus(UUID vehicleId, UUID zoneId, SessionStatus status);

    @Modifying
    @Query("""
            UPDATE ParkingSession s
            SET s.status = :next
            WHERE s.id = :id
              AND s.status = :expected
            """)
    int transition(@Param("id") UUID id,
                   @Param("expected") SessionStatus expected,
                   @Param("next") SessionStatus next);

    @Modifying
    @Query("""
            UPDATE ParkingSession s
            SET s.status = :next,
                s.startTime = :startTime,
                s.endTime = :endTime
            WHERE s.id = :id
              AND s.status = :expected
            """)
    int activate(@Param("id") UUID id,
                 @Param("expected") SessionStatus expected,
                 @Param("next") SessionStatus next,
                 @Param("startTime") Instant startTime,
                 @Param("endTime") Instant endTime);
    @Modifying
    @Query("""
        UPDATE ParkingSession s
        SET s.status = :expired
        WHERE s.status = :active
          AND s.endTime <= :now
        """)
    int expireEnded(@Param("active") SessionStatus active,
                    @Param("expired") SessionStatus expired,
                    @Param("now") Instant now);
}