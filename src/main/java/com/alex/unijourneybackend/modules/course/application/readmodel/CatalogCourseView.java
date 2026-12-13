package com.alex.unijourneybackend.modules.course.application.readmodel;

import java.util.List;

/** A course in the public catalog of a degree course. Of the professor only the name is public. */
public record CatalogCourseView(
    String name,
    String type,
    Integer cfu,
    Integer yearOfStudy,
    boolean mandatoryCourse,
    String degreeCourseName,
    Professor professor,
    List<Module> modules
) {

    public CatalogCourseView {
        modules = modules == null ? List.of() : List.copyOf(modules);
    }

    public record Professor(String firstName, String lastName) {}

    /** A module of an integrated course, with its own professor. */
    public record Module(String name, Integer cfu, Professor professor) {}
}
