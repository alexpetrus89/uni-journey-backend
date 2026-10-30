package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.validation.guard.Guard;

public record PhoneNumber(String value) {

    /** '+' opzionale + fino a 15 cifre (E.164). Usata anche per la lunghezza della colonna. */
    public static final int PHONE_MAX_LENGTH = 16;

    private static final Pattern FORMAT = Pattern.compile("^\\+?\\d{7,15}$");

    public PhoneNumber {
        Guard.notNull(value, "phone must not be null");
        Guard.isTrue(FORMAT.matcher(value).matches(), "invalid phone format");
    }


}
