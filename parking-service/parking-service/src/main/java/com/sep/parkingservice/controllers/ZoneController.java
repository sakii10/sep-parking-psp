package com.sep.parkingservice.controllers;

import com.sep.parkingservice.config.ParkingUserDetails;
import com.sep.parkingservice.dto.requests.StartSessionRequest;
import com.sep.parkingservice.entities.ParkingZone;
import com.sep.parkingservice.entities.ZonePrice;
import com.sep.parkingservice.repositories.ParkingZoneRepository;
import com.sep.parkingservice.repositories.ZonePriceRepository;
import com.sep.parkingservice.services.SessionService;
import com.sep.parkingservice.services.SessionService.SessionQuote;
import com.sep.parkingservice.services.VehicleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.validation.BindingResult;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.server.ResponseStatusException;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

@Controller
@RequiredArgsConstructor
public class ZoneController {

    private final ParkingZoneRepository zoneRepository;
    private final ZonePriceRepository zonePriceRepository;
    private final VehicleService vehicleService;
    private final SessionService sessionService;

    @GetMapping("/zones")
    public String list(Model model) {
        List<ZoneView> zones = zoneRepository.findByActiveTrueOrderByNameAsc().stream()
                .map(zone -> new ZoneView(zone, zonePriceRepository.findByZone_IdOrderByValidFromTimeAsc(zone.getId())))
                .toList();
        model.addAttribute("zones", zones);
        return "zones";
    }

    @GetMapping("/zones/{zoneId}")
    public String form(@PathVariable("zoneId") UUID zoneId,
                       @AuthenticationPrincipal ParkingUserDetails user,
                       Model model) {
        return renderForm(zoneId, user.id(), null, model);
    }

    @PostMapping("/sessions/quote")
    public String quote(@Valid StartSessionRequest request,
                        BindingResult bindingResult,
                        @AuthenticationPrincipal ParkingUserDetails user,
                        Model model) {
        if (request.zoneId() == null) {
            return "redirect:/zones";
        }
        if (bindingResult.hasErrors()) {
            return renderForm(request.zoneId(), user.id(), "Please choose a vehicle and a duration.", model);
        }
        try {
            SessionQuote quote = sessionService.quote(user.id(), request);
            model.addAttribute("quote", quote);
            return "session-confirm";
        } catch (ResponseStatusException e) {
            return renderForm(request.zoneId(), user.id(), e.getReason(), model);
        }
    }

    @PostMapping("/sessions/start")
    public String start(@Valid StartSessionRequest request,
                        BindingResult bindingResult,
                        @AuthenticationPrincipal ParkingUserDetails user,
                        Model model) {
        if (request.zoneId() == null) {
            return "redirect:/zones";
        }
        if (bindingResult.hasErrors()) {
            return renderForm(request.zoneId(), user.id(), "Please choose a vehicle and a duration.", model);
        }
        try {
            return "redirect:" + sessionService.startSession(user.id(), request);
        } catch (ResponseStatusException e) {
            return renderForm(request.zoneId(), user.id(), e.getReason(), model);
        }
    }

    private String renderForm(UUID zoneId, UUID userId, String error, Model model) {
        ParkingZone zone = zoneRepository.findById(zoneId)
                .filter(ParkingZone::isActive)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Zone not found"));

        List<Integer> durations = new ArrayList<>();
        for (int minutes = zone.getMinDurationMinutes();
             minutes <= zone.getMaxDurationMinutes();
             minutes += zone.getDurationStepMinutes()) {
            durations.add(minutes);
        }

        model.addAttribute("zone", zone);
        model.addAttribute("vehicles", vehicleService.list(userId));
        model.addAttribute("durations", durations);
        model.addAttribute("error", error);
        return "zone-start";
    }

    public record ZoneView(ParkingZone zone, List<ZonePrice> prices) {
    }
}