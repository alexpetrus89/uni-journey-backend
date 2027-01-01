package com.alex.unijourneybackend.common.domain.time;

import java.time.LocalDate;
import java.time.Month;
import java.time.MonthDay;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.exception.DomainValidationException;

/**
 * An academic year, from 1 September to 31 August: {@code 2026/2027} starts on 1 September 2026.
 * <p>
 * A university may begin in another month ({@code app.academic-year.first-month}). Like the time zone it holds for the whole
 * installation and is chosen once, before the first enrollment: the years already saved would otherwise change meaning.
 * It cannot be part of a regulation, because finding the regulation of a day takes its academic year first.
 *
 * @param startYear the calendar year in which the academic year starts
 */
public record AcademicYear(int startYear) implements Comparable<AcademicYear> {

    private static final int LAST_YEAR = 9998;

    private static volatile Month firstMonth = Month.SEPTEMBER;

    /** A year may come from a request: beyond these limits the years counted from it would overflow. */
    public AcademicYear {
        if (startYear < 1 || startYear > LAST_YEAR) throw new DomainValidationException("The academic year is not valid.");
    }

    /** Only at the start of the application. */
    public static void beginIn(Month month) { firstMonth = Objects.requireNonNull(month, "month must not be null"); }

    public static AcademicYear of(LocalDate date) {
        Objects.requireNonNull(date, "date must not be null");
        return new AcademicYear(date.getMonthValue() >= firstMonth.getValue() ? date.getYear() : date.getYear() - 1);
    }

    /** 1 September of the start year, unless the university begins in another month. */
    public LocalDate firstDay() { return LocalDate.of(startYear, firstMonth, 1); }

    /** 31 August of the following year, unless the university begins in another month. */
    public LocalDate lastDay() { return firstDay().plusYears(1).minusDays(1); }

    /** That day in this academic year, which starts in one calendar year and ends in the next. */
    public LocalDate dayOf(MonthDay day) {
        LocalDate inStartYear = day.atYear(startYear);
        return contains(inStartYear) ? inStartYear : day.atYear(startYear + 1);
    }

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
