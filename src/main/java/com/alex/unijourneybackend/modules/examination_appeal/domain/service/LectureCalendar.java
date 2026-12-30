package com.alex.unijourneybackend.modules.examination_appeal.domain.service;

import java.time.LocalDate;
import java.time.MonthDay;
import java.util.Objects;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;

/**
 * When the lectures of each semester end, the same days every academic year. An exam opens to a
 * student once the lectures that prepare it are over: one date answers both "not an exam of a later
 * year" and "not before the end of its semester".
 *
 * @param firstSemesterEnd  last day of the lectures of the first semester
 * @param secondSemesterEnd last day of the lectures of the second semester
 */
public record LectureCalendar(MonthDay firstSemesterEnd, MonthDay secondSemesterEnd) {

    public LectureCalendar {
        Objects.requireNonNull(firstSemesterEnd, "firstSemesterEnd must not be null");
        Objects.requireNonNull(secondSemesterEnd, "secondSemesterEnd must not be null");
        AcademicYear any = new AcademicYear(2026);
        Guard.isTrue(dayIn(any, firstSemesterEnd).isBefore(dayIn(any, secondSemesterEnd)), "the first semester must end before the second");
    }

    public LocalDate lecturesEnd(AcademicYear year, int semester) {
        return dayIn(year, semester == 1 ? firstSemesterEnd : secondSemesterEnd);
    }

    /**
     * First day on which a student can sit the exam.
     *
     * @param yearsCountedFrom a day of the academic year in which the student was, or would have been, in the first year
     * @param yearOfPlan year of the course in the student's plan, from 1
     * @param semester   semester of its lectures, 1 or 2
     */
    public LocalDate examsOpenOn(LocalDate yearsCountedFrom, int yearOfPlan, int semester) {
        AcademicYear taught = new AcademicYear(AcademicYear.of(yearsCountedFrom).startYear() + yearOfPlan - 1);
        return lecturesEnd(taught, semester).plusDays(1);
    }

    /** The academic year starts in one calendar year and ends in the next. */
    private static LocalDate dayIn(AcademicYear year, MonthDay day) {
        LocalDate inStartYear = day.atYear(year.startYear());
        return year.contains(inStartYear) ? inStartYear : day.atYear(year.startYear() + 1);
    }
}
