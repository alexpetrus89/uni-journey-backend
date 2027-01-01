package com.alex.unijourneybackend.modules.student.web.dto;

import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/me/profiles/student} and {@code POST /api/v1/accounts/{id}/profiles/STUDENT}. */
public record AddStudentProfileRequest(

    @NotBlank(message = "Degree course is required")
    String degreeCourseName,

    // null: the first curriculum of the degree course, if it has any
    @Size(max = 100, message = "Curriculum must be at most {max} characters")
    String curriculum,

    @NotBlank(message = "ordering is required")
    @Size(max = 255, message = "ordering must be at most {max} characters")
    String ordering,

    // a master's degree course asks who holds no bachelor's degree of this university for that of another one
    @Valid
    ExternalDegreeRequest externalDegree

) {}
