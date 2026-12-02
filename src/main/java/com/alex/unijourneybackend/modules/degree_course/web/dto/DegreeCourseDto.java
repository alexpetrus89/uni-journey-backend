package com.alex.unijourneybackend.modules.degree_course.web.dto;

import com.alex.unijourneybackend.modules.degree_course.domain.valueobject.DegreeCourseId;
import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

/** Degree course as exposed by the REST API (read-only). */
public record DegreeCourseDto(DegreeCourseId id, String name, DegreeType graduationClass, int duration) {}
