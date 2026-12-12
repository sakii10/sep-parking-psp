package com.sep.bankservice.controllers;

import com.sep.bankservice.entities.BankTransaction;
import com.sep.bankservice.enums.BankTransactionStatus;
import com.sep.bankservice.repositories.BankTransactionRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Controller;
import org.springframework.ui.Model;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.server.ResponseStatusException;

import com.sep.bankservice.dto.requests.CardPaymentRequest;
import com.sep.bankservice.services.CardPaymentService;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.beans.factory.annotation.Value;
import java.time.Instant;

@Controller
@RequestMapping("/pay")
@RequiredArgsConstructor
public class PaymentPageController {

    private final BankTransactionRepository transactionRepository;
    private final CardPaymentService cardPaymentService;
    @Value("${bank.psp-return-url}")
    private String pspReturnUrl;

    @GetMapping("/{paymentId}")
    public String showForm(@PathVariable("paymentId") String paymentId,
                           @RequestParam(name = "error", defaultValue = "false") boolean error,
                           Model model) {
        BankTransaction transaction = transactionRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));

        if (!isUsable(transaction)) {
            return "redirect:/pay/" + paymentId + "/result";
        }

        model.addAttribute("paymentId", paymentId);
        model.addAttribute("amount", transaction.getAmount());
        model.addAttribute("currency", transaction.getCurrency());
        model.addAttribute("error", error);
        return "payment-card";
    }

    @PostMapping("/{paymentId}")
    public String submit(@PathVariable("paymentId") String paymentId,
                         CardPaymentRequest request) {
        boolean formOk = cardPaymentService.pay(paymentId, request);
        if (!formOk) {
            return "redirect:/pay/" + paymentId + "?error=true";
        }
        return "redirect:" + pspReturnUrl + "?paymentId=" + paymentId;
    }

    @GetMapping("/{paymentId}/result")
    public String result(@PathVariable("paymentId") String paymentId, Model model) {
        BankTransaction transaction = transactionRepository.findByPaymentId(paymentId)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Payment not found"));

        model.addAttribute("status", transaction.getStatus());
        model.addAttribute("amount", transaction.getAmount());
        model.addAttribute("currency", transaction.getCurrency());
        return "payment-result";
    }

    private boolean isUsable(BankTransaction transaction) {
        return transaction.getStatus() == BankTransactionStatus.CREATED
                && !transaction.isAttemptUsed()
                && transaction.getPaymentUrlExpiresAt().isAfter(Instant.now());
    }
}