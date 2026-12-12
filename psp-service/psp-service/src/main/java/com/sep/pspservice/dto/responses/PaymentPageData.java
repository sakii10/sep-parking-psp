package com.sep.pspservice.dto.responses;

import java.math.BigDecimal;
import java.util.List;

public record PaymentPageData(BigDecimal amount, String currency, List<MethodOption> methods) {

    public record MethodOption(String code, String name) {
    }
}