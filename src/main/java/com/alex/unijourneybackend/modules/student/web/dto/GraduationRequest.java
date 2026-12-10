package com.alex.unijourneybackend.modules.student.web.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/students/{id}/graduation}: final grade out of 110, honours only with 110. */
public record GraduationRequest(

    @NotNull(message = "final grade is required")
    @Min(value = 66, message = "final grade must be at least {value}")
    @Max(value = 110, message = "final grade must be at most {value}")
    Integer finalGrade,

    boolean honors

) {}
