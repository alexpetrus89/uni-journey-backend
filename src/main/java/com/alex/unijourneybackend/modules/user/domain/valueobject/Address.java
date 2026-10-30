package com.alex.unijourneybackend.modules.user.domain.valueobject;

import com.alex.unijourneybackend.common.validation.guard.Guard;

public record Address(String street, String city, String country, String zipCode) {

    public static final int STREET_MAX_LENGTH = 100;
    public static final int CITY_MAX_LENGTH = 50;
    public static final int COUNTRY_MAX_LENGTH = 50;

    public Address {
        street = validateText(street, "street", STREET_MAX_LENGTH);
        city = validateText(city, "city", CITY_MAX_LENGTH);
        country = validateText(country, "country", COUNTRY_MAX_LENGTH);
        zipCode = validateZipCode(zipCode);
    }

    private static String validateText(String value, String fieldName, int maxLength) {
        Guard.hasText(value, fieldName + " must not be blank");
        String trimmed = value.trim();
        Guard.isTrue(trimmed.length() <= maxLength,
            fieldName + " must be at most " + maxLength + " characters");
        return trimmed;
    }

    private static String validateZipCode(String value) {
        Guard.hasText(value, "zipCode must not be blank");
        String trimmed = value.trim();
        Guard.isTrue(trimmed.matches("\\d{5}"), "ZIP code must be a 5-digit number");
        return trimmed;
    }

    @Override
    public String toString() {
        return "%s, %s, %s %s".formatted(street, city, zipCode, country);
    }


}
