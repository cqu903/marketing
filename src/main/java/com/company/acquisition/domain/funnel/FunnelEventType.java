package com.company.acquisition.domain.funnel;

import java.util.Arrays;

public enum FunnelEventType {
    REGISTRATION("registration"),
    APPLICATION_SUBMITTED("application_submitted"),
    APPROVAL_PASSED("approval_passed"),
    APPROVAL_REJECTED("approval_rejected"),
    FUNDING_DISBURSED("funding_disbursed");

    private final String value;

    FunnelEventType(String value) {
        this.value = value;
    }

    public String value() {
        return value;
    }

    public static FunnelEventType fromValue(String value) {
        return Arrays.stream(values())
                .filter(type -> type.value.equals(value))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("unsupported event_type '" + value + "'"));
    }
}
