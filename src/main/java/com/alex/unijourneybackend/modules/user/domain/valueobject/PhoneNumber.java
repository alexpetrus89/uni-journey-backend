package com.alex.unijourneybackend.modules.user.domain.valueobject;

import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.validation.guard.Guard;

public record PhoneNumber(String value) {

    /** '+' opzionale + fino a 15 cifre (E.164). Usata anche per la lunghezza della colonna. */
    public static final int PHONE_MAX_LENGTH = 16;

    /** Unica regola di formato del telefono: la usano anche DTO e Command (e il form Angular la replica). */
    public static final String REGEX = "^\\+?\\d{7,15}$";
    public static final String FORMAT_MESSAGE = "Phone number must contain 7 to 15 digits, optionally starting with +";

    private static final Pattern FORMAT = Pattern.compile(REGEX);

    public PhoneNumber {
        Guard.notNull(value, "phone must not be null");
        Guard.isTrue(FORMAT.matcher(value).matches(), FORMAT_MESSAGE);
    }


}
