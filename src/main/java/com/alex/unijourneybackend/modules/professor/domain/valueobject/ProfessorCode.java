package com.alex.unijourneybackend.modules.professor.domain.valueobject;

import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.validation.guard.Guard;



public record ProfessorCode(String value) {

    public static final int LENGTH = 8;
    public static final Pattern FORMAT = Pattern.compile("^[A-Z0-9]{" + LENGTH + "}$");

    public ProfessorCode {
        Guard.notNull(value, "professor code must not be null");
        Guard.isTrue(FORMAT.matcher(value).matches(),
            "professor code must be a string of exactly 8 uppercase letters or digits");
    }

    public static boolean isValid(String value) { return value != null && FORMAT.matcher(value).matches(); }

    @Override public String toString() { return value; }


}