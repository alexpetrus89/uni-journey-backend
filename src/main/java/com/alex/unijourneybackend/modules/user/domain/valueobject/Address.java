package com.alex.unijourneybackend.modules.user.domain.valueobject;

import com.alex.unijourneybackend.common.domain.guard.Guard;

public record Address(String street, String city, String country, String zipCode) {

    public static final String ITALY = "IT";
    /** Postcodes differ from country to country (letters, spaces, hyphens), but all have a digit: only the Italian one has a known form. */
    public static final String POSTCODE_REGEX = "(?=.{3,10}$)(?=.*[0-9])[A-Za-z0-9]++([ -][A-Za-z0-9]++)*+";
    public static final String POSTCODE_MESSAGE = "The postcode must have 3 to 10 letters or digits, one digit at least";

    public static final int STREET_MAX_LENGTH = 100;
    public static final int CITY_MAX_LENGTH = 50;
    public static final int COUNTRY_MAX_LENGTH = 50;

    public Address {
        street = validateText(street, "street", STREET_MAX_LENGTH);
        city = validateText(city, "city", CITY_MAX_LENGTH);
        country = validateText(country, "country", COUNTRY_MAX_LENGTH);
        zipCode = validateZipCode(zipCode, country);
    }

    private static String validateText(String value, String fieldName, int maxLength) {
        Guard.hasText(value, fieldName + " must not be blank");
        String trimmed = value.trim();
        Guard.isTrue(trimmed.length() <= maxLength, fieldName + " must be at most " + maxLength + " characters");
        return trimmed;
    }

    private static String validateZipCode(String value, String country) {
        Guard.hasText(value, "zipCode must not be blank");
        String trimmed = value.trim();
        if (ITALY.equals(country)) Guard.isTrue(trimmed.matches("\\d{5}"), "ZIP code must be a 5-digit number");
        else Guard.isTrue(trimmed.matches(POSTCODE_REGEX), POSTCODE_MESSAGE);
        return trimmed;
    }

    @Override
    public String toString() {
        return "%s, %s, %s %s".formatted(street, city, zipCode, country);
    }


}
