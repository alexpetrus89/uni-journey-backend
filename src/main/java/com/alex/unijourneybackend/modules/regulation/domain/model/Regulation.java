package com.alex.unijourneybackend.modules.regulation.domain.model;

import java.time.MonthDay;
import java.util.Collection;
import java.util.Comparator;
import java.util.Map;

import com.alex.unijourneybackend.common.domain.guard.Guard;
import com.alex.unijourneybackend.common.domain.time.AcademicYear;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

/**
 * The thresholds of the university from an academic year on. A regulation that has begun never changes: who started a
 * career under it keeps its rules, and a new one is written for the years to come.
 * <p>
 * The limits of the law are constants here and not fields: D.M. 1648/2023 for the bachelor's degrees and 1649/2023 for the
 * master's ones (at most 20 and 12 exams, 30 for the five-year ones, at least 12 and 8 CFU of free choice). A university may only be stricter.
 *
 * @param firstYear            the first academic year it holds in
 * @param firstSemesterEnd     last day of the lectures of the first semester, the same every year
 * @param secondSemesterEnd    last day of the lectures of the second semester
 * @param secondYearEntryCfu   recognised CFU that suggest the second year to who changes to a bachelor's or a five-year degree course
 * @param thirdYearEntryCfu    the same for the third year
 * @param yearCfuTolerance     how far from 60 the CFU of a year of a curriculum may be
 * @param bachelorFreeChoiceCfu least CFU of free choice in a bachelor's curriculum
 * @param masterFreeChoiceCfu  the same in a master's curriculum
 * @param bachelorMaxExams     most exams of a bachelor's curriculum, the free choices as one
 * @param masterMaxExams       the same for a master's curriculum
 * @param singleCycleFreeChoiceCfu least CFU of free choice in a curriculum of a five-year master's degree course
 * @param singleCycleMaxExams  most exams of such a curriculum
 * @param internshipRequired   every curriculum has an internship; otherwise it may have one
 * @param moduleValidityYears  academic years in which a passed module of an integrated course counts, that of the exam included
 */
public record Regulation(
    AcademicYear firstYear,
    MonthDay firstSemesterEnd,
    MonthDay secondSemesterEnd,
    int secondYearEntryCfu,
    int thirdYearEntryCfu,
    int yearCfuTolerance,
    int bachelorFreeChoiceCfu,
    int masterFreeChoiceCfu,
    int bachelorMaxExams,
    int masterMaxExams,
    int singleCycleFreeChoiceCfu,
    int singleCycleMaxExams,
    boolean internshipRequired,
    int moduleValidityYears
) {

    /** D.M. 270/2004, art. 5: the CFU of a year, on average. */
    public static final int YEAR_CFU = 60;
    public static final int MAX_TOLERANCE = 30;
    public static final int LAW_BACHELOR_FREE_CHOICE = 12;
    public static final int LAW_MASTER_FREE_CHOICE = 8;
    public static final int LAW_BACHELOR_EXAMS = 20;
    public static final int LAW_MASTER_EXAMS = 12;
    /** Of a five-year degree course, whose free choices have the limit of every master. */
    public static final int LAW_SINGLE_CYCLE_EXAMS = 30;
    public static final int MAX_MODULE_VALIDITY = 5;
    public static final int LAST_FIRST_YEAR = 2200;

    public Regulation {
        Guard.notNull(firstYear, "The first academic year is mandatory.");
        Guard.isTrue(firstYear.startYear() >= 1900 && firstYear.startYear() <= LAST_FIRST_YEAR, "The first academic year is not valid.");
        Guard.notNull(firstSemesterEnd, "The last day of lectures of the first semester is mandatory.");
        Guard.notNull(secondSemesterEnd, "The last day of lectures of the second semester is mandatory.");
        Guard.isTrue(firstYear.dayOf(firstSemesterEnd).isBefore(firstYear.dayOf(secondSemesterEnd)),
            "The lectures of the first semester must end before those of the second.");
        between(secondYearEntryCfu, 1, YEAR_CFU, "The CFU for the second year");
        between(thirdYearEntryCfu, secondYearEntryCfu + 1, 2 * YEAR_CFU, "The CFU for the third year");
        between(yearCfuTolerance, 0, MAX_TOLERANCE, "The tolerance on the CFU of a year");
        between(bachelorFreeChoiceCfu, LAW_BACHELOR_FREE_CHOICE, YEAR_CFU, "The free choices of a bachelor's degree");
        between(masterFreeChoiceCfu, LAW_MASTER_FREE_CHOICE, YEAR_CFU, "The free choices of a master's degree");
        between(bachelorMaxExams, 1, LAW_BACHELOR_EXAMS, "The exams of a bachelor's degree");
        between(masterMaxExams, 1, LAW_MASTER_EXAMS, "The exams of a master's degree");
        between(singleCycleFreeChoiceCfu, LAW_MASTER_FREE_CHOICE, YEAR_CFU, "The free choices of a five-year degree");
        between(singleCycleMaxExams, 1, LAW_SINGLE_CYCLE_EXAMS, "The exams of a five-year degree");
        between(moduleValidityYears, 1, MAX_MODULE_VALIDITY, "The academic years in which a module counts");
    }

    /** Which one holds in that year: the last that has begun. The first one also holds for the years before it. */
    public static Regulation inForceIn(AcademicYear year, Collection<Regulation> all) {
        Comparator<Regulation> byYear = Comparator.comparing(Regulation::firstYear);
        return all.stream().filter(one -> !year.isBefore(one.firstYear)).max(byYear)
            .or(() -> all.stream().min(byYear))
            .orElseThrow(() -> new IllegalStateException("The university has no regulation."));
    }

    public boolean hasBegun(AcademicYear current) { return !current.isBefore(firstYear); }

    public int freeChoiceCfu(DegreeType type) {
        return switch (type) {
            case BACHELOR -> bachelorFreeChoiceCfu;
            case SINGLE_CYCLE -> singleCycleFreeChoiceCfu;
            case MASTER, PHD -> masterFreeChoiceCfu;
        };
    }

    public int maxExams(DegreeType type) {
        return switch (type) {
            case BACHELOR -> bachelorMaxExams;
            case SINGLE_CYCLE -> singleCycleMaxExams;
            case MASTER, PHD -> masterMaxExams;
        };
    }

    /** Year of course -> recognised CFU that suggest it. Empty where nothing suggests a year. */
    public Map<Integer, Integer> entryCfu(DegreeType type) {
        return type == DegreeType.BACHELOR || type == DegreeType.SINGLE_CYCLE ? Map.of(2, secondYearEntryCfu, 3, thirdYearEntryCfu) : Map.of();
    }

    /** The last academic year in which a module passed in {@code passed} counts. */
    public AcademicYear moduleValidThrough(AcademicYear passed) {
        return new AcademicYear(passed.startYear() + moduleValidityYears - 1);
    }

    private static void between(int value, int min, int max, String what) {
        Guard.isTrue(value >= min && value <= max, "%s must be between %d and %d.".formatted(what, min, max));
    }
}
