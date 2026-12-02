package com.alex.unijourneybackend.modules.degree_course.web.mapper;

import com.alex.unijourneybackend.modules.degree_course.domain.model.DegreeCourse;
import com.alex.unijourneybackend.modules.degree_course.web.dto.DegreeCourseDto;

public final class DegreeCourseMapper {

    private DegreeCourseMapper() {}

    public static DegreeCourseDto toDto(DegreeCourse degreeCourse) {
        if (degreeCourse == null) return null;
        return new DegreeCourseDto(
            degreeCourse.getId(),
            degreeCourse.getName(),
            degreeCourse.getGraduationClass(),
            degreeCourse.getDuration()
        );
    }
}
