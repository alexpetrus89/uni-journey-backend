package com.alex.unijourneybackend.common.validation.guard;

public final class Guard {
    private Guard() { }

    public static <T> T notNull(T value, String message) {
        if (value == null) throw new IllegalArgumentException(message);
        return value;
    }

    public static void hasText(String value, String message) {
        if (value == null || value.isBlank()) throw new IllegalArgumentException(message);
    }

    public static void isTrue(boolean condition, String message) {
        if (!condition) throw new IllegalArgumentException(message);
    }


}