package com.alex.unijourneybackend.modules.admin.domain.valueobject;

import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.validation.guard.Guard;

public record AdminCode(String value) {

    public static final String PREFIX = "ADM";
    public static final int SUFFIX_LENGTH = 8;
    /** PREFIX + SUFFIX_LENGTH. Letterale perché usato dentro @Column (serve una costante di compilazione). */
    public static final int LENGTH = 11;

    public static final Pattern FORMAT =
        Pattern.compile("^" + PREFIX + "[A-Z0-9]{" + SUFFIX_LENGTH + "}$");

    public AdminCode {
        Guard.notNull(value, "admin code must not be null");
        Guard.isTrue(FORMAT.matcher(value).matches(), "admin code must match pattern ADMXXXXXXXX");
    }

    public static boolean isValid(String value) {
        return value != null && FORMAT.matcher(value).matches();
    }

    @Override
    public String toString() { return value; }


}