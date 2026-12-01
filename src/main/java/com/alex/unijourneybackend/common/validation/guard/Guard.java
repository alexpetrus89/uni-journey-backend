package com.alex.unijourneybackend.common.validation.guard;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

public final class Guard {
    private Guard() { }

    public static <T> T notNull(T value, String message) {
        if (value == null) throw new DomainValidationException(message);
        return value;
    }

    public static void hasText(String value, String message) {
        if (value == null || value.isBlank()) throw new DomainValidationException(message);
    }

    public static void isTrue(boolean condition, String message) {
        if (!condition) throw new DomainValidationException(message);
    }


}