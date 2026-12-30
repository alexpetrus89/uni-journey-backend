package com.alex.unijourneybackend.modules.student.web.model;

import java.util.List;

import org.springframework.hateoas.RepresentationModel;

/** The student's study plan; each replaceable course carries a {@code replace} link. */
public class StudyPlanModel extends RepresentationModel<StudyPlanModel> {

    private final String ordering;
    private final String curriculum;
    private final List<StudyPlanCourseModel> courses;
    private final List<PlanSlotModel> slots;

    public StudyPlanModel(String ordering, String curriculum, List<StudyPlanCourseModel> courses, List<PlanSlotModel> slots) {
        this.ordering = ordering;
        this.curriculum = curriculum;
        this.courses = List.copyOf(courses);
        this.slots = List.copyOf(slots);
    }

    public String getOrdering() { return ordering; }
    public String getCurriculum() { return curriculum; }
    public List<StudyPlanCourseModel> getCourses() { return courses; }
    public List<PlanSlotModel> getSlots() { return slots; }


}
