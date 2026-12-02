package com.alex.unijourneybackend.modules.course.application.readmodel;

/** A course in the public catalog of a degree course. Of the professor only the name is public. */
public record CatalogCourseView(
    String name,
    String type,
    Integer cfu,
    Integer yearOfStudy,
    boolean mandatoryCourse,
    String degreeCourseName,
    Professor professor
) {

    public record Professor(String firstName, String lastName) {}
}
