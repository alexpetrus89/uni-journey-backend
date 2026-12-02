package com.alex.unijourneybackend.modules.degree_course.application.query.catalog;

import java.util.List;
import java.util.UUID;

import com.alex.unijourneybackend.modules.degree_course.domain.enums.DegreeType;

/**
 * Read model of the degree-course catalog.
 * <p>
 * Plain types and records only: it is cached in Redis (cache {@code degreeCourses}) with a
 * typed JSON serializer, without polymorphic type information.
 */
public record DegreeCourseCatalog(List<Entry> degreeCourses) {

    public DegreeCourseCatalog {
        degreeCourses = List.copyOf(degreeCourses);
    }

    public record Entry(UUID id, String name, DegreeType graduationClass, int duration) {}


}
