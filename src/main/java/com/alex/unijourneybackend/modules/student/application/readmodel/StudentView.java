package com.alex.unijourneybackend.modules.student.application.readmodel;

import java.time.LocalDate;
import java.util.Set;


/** A student as seen by an administrator: the current career, with the actions allowed on it. */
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
    StudyPlanView studyPlan,
    CareerView career,
    Set<CareerAction> actions
) {

    public record DegreeCourse(String id, String name, String graduationClass, int duration) {}
}
