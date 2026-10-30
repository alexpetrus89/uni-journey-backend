package com.alex.unijourneybackend.modules.student.domain.valueobject;

import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.validation.guard.Guard;


public record Register(String value) {

    public static final int LENGTH = 6;
    public static final Pattern FORMAT = Pattern.compile("^\\d{" + LENGTH + "}$");

    public Register {
        Guard.notNull(value, "register must not be null");
        Guard.isTrue(FORMAT.matcher(value).matches(), "register must be a string of exactly 6 digits");
    }

    public static boolean isValid(String value) { return value != null && FORMAT.matcher(value).matches(); }

    @Override public String toString() { return value; }


}