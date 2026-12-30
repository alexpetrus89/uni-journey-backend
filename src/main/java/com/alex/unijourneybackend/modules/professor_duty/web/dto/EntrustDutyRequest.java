package com.alex.unijourneybackend.modules.professor_duty.web.dto;

import com.alex.unijourneybackend.modules.professor.domain.valueobject.ProfessorCode;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

/** The professor who gets the duty. */
public record EntrustDutyRequest(
    @NotNull(message = "professorCode is required")
    @Pattern(regexp = "^[A-Z0-9]{" + ProfessorCode.LENGTH + "}$", message = "professorCode must be 8 uppercase letters or digits")
    String professorCode
) {}
