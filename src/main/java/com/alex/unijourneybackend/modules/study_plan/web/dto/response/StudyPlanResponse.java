package com.alex.unijourneybackend.modules.study_plan.web.dto.response;

import java.util.List;

public record StudyPlanResponse(

    String ordering,
    List<CourseDto> courses
) {
    public record CourseDto(
        String name,
        String degreeCourse,
        Integer cfu,
        Integer yearOfStudy,
        boolean mandatoryCourse,
        String type
    ) {}

}
