package com.sep.parkingservice.services;

import com.sep.parkingservice.dto.requests.AddVehicleRequest;
import com.sep.parkingservice.entities.Vehicle;
import com.sep.parkingservice.repositories.AppUserRepository;
import com.sep.parkingservice.repositories.VehicleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class VehicleService {

    private final VehicleRepository vehicleRepository;
    private final AppUserRepository userRepository;

    public List<Vehicle> list(UUID userId) {
        return vehicleRepository.findByUser_IdAndActiveTrueOrderByPlateNumberAsc(userId);
    }

    @Transactional
    public void add(UUID userId, AddVehicleRequest request) {
        String plate = request.plateNumber() == null ? "" : request.plateNumber().replaceAll("[\\s-]", "").toUpperCase();
        if (!plate.matches("[A-Z0-9]{3,16}")) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Enter a valid plate number (letters and digits only).");
        }

        String label = request.label() == null ? null : request.label().trim();
        if (label != null && label.length() > 100) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "The label is too long.");
        }
        if (label != null && label.isEmpty()) {
            label = null;
        }

        Optional<Vehicle> existing = vehicleRepository.findByUser_IdAndPlateNumber(userId, plate);
        if (existing.isPresent()) {
            Vehicle vehicle = existing.get();
            if (vehicle.isActive()) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "This vehicle is already in your list.");
            }
            vehicle.setActive(true);
            vehicle.setLabel(label);
            return;
        }

        Vehicle vehicle = new Vehicle();
        vehicle.setUser(userRepository.getReferenceById(userId));
        vehicle.setPlateNumber(plate);
        vehicle.setLabel(label);
        vehicleRepository.save(vehicle);
    }

    @Transactional
    public void deactivate(UUID userId, UUID vehicleId) {
        Vehicle vehicle = vehicleRepository.findByIdAndUser_Id(vehicleId, userId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Vehicle not found"));
        vehicle.setActive(false);
    }
}