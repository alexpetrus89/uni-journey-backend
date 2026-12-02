package com.alex.unijourneybackend.modules.study_plan.web.dto;

import com.alex.unijourneybackend.modules.study_plan.web.validation.SwapCoursesConstraint;

import jakarta.validation.constraints.NotBlank;

@SwapCoursesConstraint
public record SwapCoursesRequest(

    @NotBlank(message = "course to add must not be blank")
    String courseToAdd,

    @NotBlank(message = "degree course of course to add must not be blank")
    String degreeCourseOfCourseToAdd,

    @NotBlank(message = "course to remove must not be blank")
    String courseToRemove,

    @NotBlank(message = "degree course of course to remove must not be blank")
    String degreeCourseOfCourseToRemove

) {}
