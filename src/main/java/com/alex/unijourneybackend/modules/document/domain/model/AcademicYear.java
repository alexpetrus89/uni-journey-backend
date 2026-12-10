package com.alex.unijourneybackend.modules.document.domain.model;

import java.time.LocalDate;
import java.time.Month;
import java.util.Objects;

/**
 * An academic year, from 1 September to 31 August: {@code 2026/2027} starts on 1 September 2026,
 * so an enrollment made in September (or later in the autumn) belongs to the year that is starting.
 */
public record AcademicYear(int startYear) {

    private static final Month FIRST_MONTH = Month.SEPTEMBER;

    public static AcademicYear of(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return new AcademicYear(date.getMonthValue() >= FIRST_MONTH.getValue() ? date.getYear() : date.getYear() - 1);
    }

    /**
     * The year of course of a career enrolled in {@code enrolled} during this academic year:
     * 1 in the year of enrollment. Past the legal duration the student is "fuori corso".
     */
    public int yearOfCourseSince(AcademicYear enrolled) {
        return Math.max(1, startYear - enrolled.startYear + 1);
    }

    @Override
    public String toString() { return startYear + "/" + (startYear + 1); }
}
