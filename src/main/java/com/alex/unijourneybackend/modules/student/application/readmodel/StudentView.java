package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.time.LocalDate;

import com.alex.unijourneybackend.modules.study_plan.application.readmodel.StudyPlanView;

/** A student as seen by an administrator. */
public record StudentView(
    String id,
    String username,
    String firstName,
    String lastName,
    LocalDate dob,
    Integer age,
    String fiscalCode,
    String phone,
    String register,
    String street,
    String city,
    String country,
    String zip,
    DegreeCourse degreeCourse,
    StudyPlanView studyPlan
) {

    public record DegreeCourse(String id, String name, String graduationClass, int duration) {}
}
