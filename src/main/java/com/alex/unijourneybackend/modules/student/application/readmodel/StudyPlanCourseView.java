package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.util.List;
import java.util.Set;

public record StudyPlanCourseView(
    String name,
    String degreeCourse,
    Integer cfu,
    Integer yearOfStudy,
    boolean mandatoryCourse,
    String type,
    Set<StudyPlanAction> actions,
    List<Module> modules
) {

    public StudyPlanCourseView {
        actions = actions == null ? Set.of() : Set.copyOf(actions);
        modules = modules == null ? List.of() : List.copyOf(modules);
    }

    /** A module of an integrated course (examined on its own, recorded with the course). */
    public record Module(String name, Integer cfu) {}

    public boolean allows(StudyPlanAction action) {
        return actions.contains(action);
    }
}
