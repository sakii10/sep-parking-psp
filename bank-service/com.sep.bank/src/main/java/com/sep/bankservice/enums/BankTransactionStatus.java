package com.sep.bankservice.enums;

import java.util.EnumSet;
import java.util.Set;

public enum BankTransactionStatus {
    CREATED,
    RESERVED,
    FAILED,
    EXPIRED,
    ERROR,
    REFUNDED;

    public Set<BankTransactionStatus> allowedNext() {
        return switch (this) {
            case CREATED -> EnumSet.of(RESERVED, FAILED, EXPIRED, ERROR);
            case RESERVED -> EnumSet.of(REFUNDED);
            case FAILED, EXPIRED, ERROR, REFUNDED -> EnumSet.noneOf(BankTransactionStatus.class);
        };
    }

    public boolean canTransitionTo(BankTransactionStatus next) {
        return allowedNext().contains(next);
    }

    public boolean isFinal() {
        return allowedNext().isEmpty();
    }
}