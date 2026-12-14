package com.sep.parkingservice.controllers;

import com.sep.parkingservice.config.ParkingUserDetails;
import com.sep.parkingservice.services.SessionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;

@Controller
@RequiredArgsConstructor
public class SessionController {

    private final SessionQueryService sessionQueryService;

    @GetMapping("/")
    public String home(@AuthenticationPrincipal ParkingUserDetails user, Model model) {
        model.addAttribute("sessions", sessionQueryService.activeSessions(user.id()));
        return "home";
    }

    @GetMapping("/sessions")
    public String history(@AuthenticationPrincipal ParkingUserDetails user, Model model) {
        model.addAttribute("sessions", sessionQueryService.allSessions(user.id()));
        return "sessions";
    }
}