package com.alex.unijourneybackend.modules.study_plan.application.readmodel;

import java.util.Set;

public record StudyPlanCourseView(
    String name,
    String degreeCourse,
    Integer cfu,
    Integer yearOfStudy,
    boolean mandatoryCourse,
    String type,
    Set<StudyPlanAction> actions
) {

    public StudyPlanCourseView {
        actions = actions == null ? Set.of() : Set.copyOf(actions);
    }

    public boolean allows(StudyPlanAction action) {
        return actions.contains(action);
    }
}
