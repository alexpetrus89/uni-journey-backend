package com.alex.unijourneybackend.modules.study_plan.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;

/** The student's study plan; each replaceable course carries a {@code replace} link. */
public class StudyPlanModel extends RepresentationModel<StudyPlanModel> {

    private final String ordering;
    private final List<StudyPlanCourseModel> courses;

    public StudyPlanModel(String ordering, List<StudyPlanCourseModel> courses) {
        this.ordering = ordering;
        this.courses = List.copyOf(courses);
    }

    public String getOrdering() { return ordering; }
    public List<StudyPlanCourseModel> getCourses() { return courses; }
}
