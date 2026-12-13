package com.sep.parkingservice.enums;

import java.util.EnumSet;
import java.util.Set;

public enum SessionStatus {
    PENDING_PAYMENT,
    ACTIVE,
    EXPIRED,
    CANCELLED;

    public Set<SessionStatus> allowedNext() {
        return switch (this) {
            case PENDING_PAYMENT -> EnumSet.of(ACTIVE, CANCELLED);
            case ACTIVE -> EnumSet.of(EXPIRED);
            case EXPIRED, CANCELLED -> EnumSet.noneOf(SessionStatus.class);
        };
    }

    public boolean canTransitionTo(SessionStatus next) {
        return allowedNext().contains(next);
    }
}