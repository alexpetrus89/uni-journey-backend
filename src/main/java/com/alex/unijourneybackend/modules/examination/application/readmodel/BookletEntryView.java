package com.alex.unijourneybackend.modules.examination.application.readmodel;

import java.time.LocalDate;
import java.util.List;

/**
 * One entry of the student's booklet (a passed examination). Read-only.
 *
 * @param modules for an integrated course, the modules whose grades made up the entry; else empty
 */
public record BookletEntryView(
    String courseName,
    Integer courseCfu,
    Integer grade,
    boolean withHonors,
    LocalDate date,
    String degreeCourseName,
    List<ModuleEntry> modules
) {

    public BookletEntryView {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }

    public BookletEntryView(String courseName, Integer courseCfu, Integer grade, boolean withHonors, LocalDate date, String degreeCourseName) {
        this(courseName, courseCfu, grade, withHonors, date, degreeCourseName, List.of());
    }

    /** A passed module of an integrated course. */
    public record ModuleEntry(String name, Integer cfu, Integer grade, boolean withHonors, LocalDate date) {}
}
