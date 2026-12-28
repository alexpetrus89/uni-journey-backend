package com.alex.unijourneybackend.modules.course.web.dto;

import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** {@code PUT .../professor}: the code of the professor who teaches the course or module from now on. */
public record AssignProfessorRequest(
    @NotNull(message = "professorCode is required")
    @Pattern(regexp = "^[A-Z0-9]{" + ProfessorCode.LENGTH + "}$", message = "professorCode must be 8 uppercase letters or digits")
    String professorCode
) {}
