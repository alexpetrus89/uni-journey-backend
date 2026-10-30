package com.alex.unijourneybackend.modules.course.web.mapper;

import com.alex.unijourneybackend.modules.course.domain.model.Course;
import com.alex.unijourneybackend.modules.course.web.dto.CourseDto;
import com.alex.unijourneybackend.modules.course.web.dto.CourseProfessorDto;
import com.alex.unijourneybackend.modules.degree_course.web.dto.DegreeCourseDto;

public final class CourseMapper {

    private CourseMapper() {}

    public static CourseDto toDto(Course course, CourseProfessorDto professor, DegreeCourseDto degreeCourse) {
        if (course == null) return null;
        return new CourseDto(
            course.getName(),
            course.getType(),
            course.getCfu(),
            course.getYearOfStudy(),
            course.isMandatoryCourse(),
            professor,
            degreeCourse
        );
    }


}
