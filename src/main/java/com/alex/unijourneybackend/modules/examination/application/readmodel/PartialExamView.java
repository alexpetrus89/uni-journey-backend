package com.alex.unijourneybackend.modules.examination.application.readmodel;

import java.time.LocalDate;
import java.util.List;

/**
 * An integrated course the student has started: some modules passed, not yet in the booklet.
 *
 * @param academicYear the academic year the passed modules belong to (e.g. 2026/2027)
 * @param validUntil   last day to pass the missing modules (end of the last academic year in which those passed all count)
 * @param lapsed       that day is over: the passed modules no longer count and must be taken again
 */
public record PartialExamView(
    String courseId,
    String courseName,
    Integer courseCfu,
    String degreeCourseName,
    List<BookletEntryView.ModuleEntry> passedModules,
    List<MissingModule> missingModules,
    String academicYear,
    LocalDate validUntil,
    boolean lapsed
) {

    public PartialExamView {
        passedModules = List.copyOf(passedModules);
        missingModules = List.copyOf(missingModules);
    }

    /** A module still to pass. */
    public record MissingModule(String name, Integer cfu) {}
}
