package com.alex.unijourneybackend.modules.course.web.dto;

/** Corso tenuto dal docente autenticato. */
public record TeachingCourseResponse(
    String id,
    String name,
    Integer cfu,
    Integer yearOfStudy,
    String degreeCourseName
) {}
