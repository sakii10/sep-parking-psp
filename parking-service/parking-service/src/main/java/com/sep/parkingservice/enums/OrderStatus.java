package com.sep.parkingservice.enums;

import java.util.EnumSet;
import java.util.Set;

public enum OrderStatus {
    CREATED,
    PENDING,
    PAID,
    FAILED,
    EXPIRED,
    REFUND_PENDING,
    REFUNDED;

    public Set<OrderStatus> allowedNext() {
        return switch (this) {
            case CREATED -> EnumSet.of(PENDING, FAILED, EXPIRED);
            case PENDING -> EnumSet.of(PAID, FAILED, EXPIRED);
            case PAID -> EnumSet.of(REFUND_PENDING);
            case REFUND_PENDING -> EnumSet.of(REFUNDED);
            case FAILED, EXPIRED, REFUNDED -> EnumSet.noneOf(OrderStatus.class);
        };
    }

    public boolean canTransitionTo(OrderStatus next) {
        return allowedNext().contains(next);
    }
}