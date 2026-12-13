package com.sep.parkingservice.controllers;

import com.sep.parkingservice.dto.requests.PspCallbackRequest;
import com.sep.parkingservice.services.PaymentSyncService;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/parking/payments")
@RequiredArgsConstructor
public class PaymentCallbackController {

    private final PaymentSyncService paymentSyncService;

    @PostMapping("/callback")
    public ResponseEntity<Void> callback(@RequestBody PspCallbackRequest request) {
        paymentSyncService.sync(request.merchantOrderId());
        return ResponseEntity.ok().build();
    }
}