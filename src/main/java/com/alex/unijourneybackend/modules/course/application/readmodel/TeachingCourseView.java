package com.alex.unijourneybackend.modules.course.application.readmodel;

/** A course taught by the authenticated professor. */
public record TeachingCourseView(String id, String name, Integer cfu, Integer yearOfStudy, String degreeCourseName) {}
