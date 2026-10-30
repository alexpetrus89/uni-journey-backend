package com.alex.unijourneybackend.modules.course.domain.valueobject;

import java.util.Objects;
import java.util.UUID;
import java.util.regex.Pattern;

import com.alex.unijourneybackend.common.validation.guard.Guard;
import com.alex.unijourneybackend.modules.study.domain.enums.MiurAcronymType;

public record MiurCourseCode(String value) {

    public static final Pattern FORMAT = Pattern.compile("^[A-Z]{3}-[0-9a-fA-F\\-]{36}$");

    public MiurCourseCode {
        Guard.notNull(value, "Course code cannot be null");
        Guard.hasText(value, "Course code cannot be blank");
        Guard.isTrue(FORMAT.matcher(value).matches(), "Invalid course code format: " + value);
    }

    public static MiurCourseCode generate(MiurAcronymType acronym) {
        Objects.requireNonNull(acronym, "MIUR acronym cannot be null");
        return new MiurCourseCode(acronym.getCode() + "-" + UUID.randomUUID());
    }

    @Override public String toString() { return value; }


}

