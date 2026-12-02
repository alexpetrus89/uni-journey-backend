package com.alex.unijourneybackend.modules.course.web.dto;

import com.alex.unijourneybackend.modules.degree_course.web.dto.DegreeCourseDto;
import com.alex.unijourneybackend.modules.study.domain.enums.CourseType;

/** Course as exposed by the public catalog (read-only). */
public record CourseDto(
    String name,
    CourseType type,
    Integer cfu,
    Integer yearOfStudy,
    boolean mandatoryCourse,
    CourseProfessorDto professor,
    DegreeCourseDto degreeCourse
) {

    /** Kept in the JSON for backward compatibility (it used to be a getter of the old class). */
    public String getDegreeCourseName() {
        return degreeCourse != null ? degreeCourse.name() : null;
    }
}
