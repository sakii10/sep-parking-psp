package com.sep.pspservice.controllers;

import com.sep.pspservice.services.BankReturnService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;

import java.util.Optional;

@Controller
@RequiredArgsConstructor
public class BankReturnController {

    private final BankReturnService bankReturnService;

    @GetMapping("/return")
    public String handleReturn(@RequestParam("paymentId") String paymentId) {
        Optional<String> redirectUrl = bankReturnService.handleReturn(paymentId);
        return redirectUrl.map(url -> "redirect:" + url).orElse("payment-status");
    }
}