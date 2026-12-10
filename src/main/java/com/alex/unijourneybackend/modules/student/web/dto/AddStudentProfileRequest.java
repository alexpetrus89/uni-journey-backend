package com.alex.unijourneybackend.modules.student.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/me/profiles/student} and {@code POST /api/v1/accounts/{id}/profiles/STUDENT}. */
public record AddStudentProfileRequest(

    @NotBlank(message = "Degree course is required")
    String degreeCourseName,

    @NotBlank(message = "ordering is required")
    @Size(max = 255, message = "ordering must be at most {max} characters")
    String ordering

) {}
