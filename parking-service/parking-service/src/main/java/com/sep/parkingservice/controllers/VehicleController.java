package com.sep.parkingservice.controllers;

import com.sep.parkingservice.config.ParkingUserDetails;
import com.sep.parkingservice.dto.requests.AddVehicleRequest;
import com.sep.parkingservice.services.VehicleService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Controller
@RequestMapping("/vehicles")
@RequiredArgsConstructor
public class VehicleController {

    private final VehicleService vehicleService;

    @GetMapping
    public String list(@AuthenticationPrincipal ParkingUserDetails user, Model model) {
        model.addAttribute("vehicles", vehicleService.list(user.id()));
        return "vehicles";
    }

    @PostMapping
    public String add(AddVehicleRequest request, @AuthenticationPrincipal ParkingUserDetails user, Model model) {
        try {
            vehicleService.add(user.id(), request);
        } catch (ResponseStatusException e) {
            model.addAttribute("vehicles", vehicleService.list(user.id()));
            model.addAttribute("error", e.getReason());
            return "vehicles";
        }
        return "redirect:/vehicles";
    }

    @PostMapping("/{id}/delete")
    public String remove(@PathVariable("id") UUID id, @AuthenticationPrincipal ParkingUserDetails user) {
        vehicleService.deactivate(user.id(), id);
        return "redirect:/vehicles";
    }
}