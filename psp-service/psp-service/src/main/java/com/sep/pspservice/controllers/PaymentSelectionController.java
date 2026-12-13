package com.sep.pspservice.controllers;

import com.sep.pspservice.dto.responses.PaymentPageData;
import com.sep.pspservice.services.PaymentSelectionService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Controller
@RequestMapping("/pay")
@RequiredArgsConstructor
public class PaymentSelectionController {

    private final PaymentSelectionService paymentSelectionService;

    @GetMapping("/{transactionId}")
    public String showPage(@PathVariable("transactionId") UUID transactionId, Model model) {
        PaymentPageData data = paymentSelectionService.getPageData(transactionId);
        model.addAttribute("transactionId", transactionId);
        model.addAttribute("amount", data.amount());
        model.addAttribute("currency", data.currency());
        model.addAttribute("methods", data.methods());
        return "payment-selection";
    }

    @PostMapping("/{transactionId}")
    public String selectMethod(@PathVariable("transactionId") UUID transactionId,
                               @RequestParam("method") String method) {
        String bankUrl = paymentSelectionService.selectMethod(transactionId, method);
        return "redirect:" + bankUrl;
    }

    @ExceptionHandler(ResponseStatusException.class)
    public String handleError(ResponseStatusException e, Model model, HttpServletResponse response) {
        response.setStatus(e.getStatusCode().value());
        model.addAttribute("message", e.getReason());
        return "payment-unavailable";
    }
}