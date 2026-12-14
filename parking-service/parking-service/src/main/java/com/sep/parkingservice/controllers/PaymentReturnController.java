package com.sep.parkingservice.controllers;

import com.sep.parkingservice.config.ParkingUserDetails;
import com.sep.parkingservice.services.PaymentSyncService;
import com.sep.parkingservice.services.SessionQueryService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

@Controller
@RequestMapping("/payment")
@RequiredArgsConstructor
public class PaymentReturnController {

    private final PaymentSyncService paymentSyncService;
    private final SessionQueryService sessionQueryService;

    @GetMapping({"/success", "/failed", "/error"})
    public String result(@RequestParam("orderId") String orderId,
                         @AuthenticationPrincipal ParkingUserDetails user,
                         Model model) {
        sessionQueryService.orderView(user.id(), orderId);
        try {
            paymentSyncService.sync(orderId);
        } catch (ResponseStatusException e) {
            model.addAttribute("syncFailed", true);
        }
        model.addAttribute("order", sessionQueryService.orderView(user.id(), orderId));
        return "payment-result";
    }
}