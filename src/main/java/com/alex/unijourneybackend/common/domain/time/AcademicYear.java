package com.alex.unijourneybackend.common.domain.time;

import java.time.LocalDate;
import java.time.Month;
import java.util.Objects;

/**
 * An academic year, from 1 September to 31 August: {@code 2026/2027} starts on 1 September 2026.
 *
 * @param startYear the calendar year in which the academic year starts
 */
public record AcademicYear(int startYear) implements Comparable<AcademicYear> {

    private static final Month FIRST_MONTH = Month.SEPTEMBER;

    public static AcademicYear of(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return new AcademicYear(date.getMonthValue() >= FIRST_MONTH.getValue() ? date.getYear() : date.getYear() - 1);
    }

    /** 1 September of the start year. */
    public LocalDate firstDay() { return LocalDate.of(startYear, FIRST_MONTH, 1); }

    /** 31 August of the following year. */
    public LocalDate lastDay() { return firstDay().plusYears(1).minusDays(1); }

    public boolean contains(LocalDate date) { return of(date).equals(this); }

    public boolean isBefore(AcademicYear other) { return startYear < other.startYear; }

    /**
     * The year of course of a career enrolled in {@code enrolled} during this academic year:
     * 1 in the year of enrollment. Past the legal duration the student is "fuori corso".
     */
    public int yearOfCourseSince(AcademicYear enrolled) {
        return Math.max(1, startYear - enrolled.startYear + 1);
    }

    @Override
    public int compareTo(AcademicYear other) { return Integer.compare(startYear, other.startYear); }

    @Override
    public String toString() { return startYear + "/" + (startYear + 1); }


}

