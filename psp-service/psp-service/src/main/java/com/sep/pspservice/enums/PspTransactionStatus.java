package com.sep.pspservice.enums;

import java.util.EnumSet;
import java.util.Set;

public enum PspTransactionStatus {
    CREATED,
    PENDING,
    SUCCESS,
    FAILED,
    ERROR,
    EXPIRED,
    REFUNDED;

    public Set<PspTransactionStatus> allowedNext() {
        return switch (this) {
            case CREATED -> EnumSet.of(PENDING, ERROR, EXPIRED);
            case PENDING -> EnumSet.of(SUCCESS, FAILED, ERROR, EXPIRED);
            case SUCCESS -> EnumSet.of(REFUNDED);
            case FAILED, ERROR, EXPIRED, REFUNDED -> EnumSet.noneOf(PspTransactionStatus.class);
        };
    }

    public boolean canTransitionTo(PspTransactionStatus next) {
        return allowedNext().contains(next);
    }
}