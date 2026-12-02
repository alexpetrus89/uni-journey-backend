package com.alex.unijourneybackend.modules.study_plan.application.readmodel;

import java.util.List;

/** The student's study plan, ordered by year of study and name. */
public record StudyPlanView(String ordering, List<StudyPlanCourseView> courses) {

    public StudyPlanView {
        courses = courses == null ? List.of() : List.copyOf(courses);
    }
}
