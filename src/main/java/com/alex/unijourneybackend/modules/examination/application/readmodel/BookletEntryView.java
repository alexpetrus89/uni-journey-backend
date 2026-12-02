package com.alex.unijourneybackend.modules.examination.application.readmodel;

import java.time.LocalDate;

/** One entry of the student's booklet (a passed examination). Read-only. */
public record BookletEntryView(
    String courseName,
    Integer courseCfu,
    Integer grade,
    boolean withHonors,
    LocalDate date,
    String degreeCourseName
) {}
