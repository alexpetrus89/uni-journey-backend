package com.alex.unijourneybackend.modules.account.web.dto;

import com.alex.unijourneybackend.modules.user.web.dto.request.ExternalDegreeRequest;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Size;

/**
 * Optional body of {@code POST /api/v1/accounts/{id}/profiles/{ROLE}}: used only for STUDENT
 * ({@code degreeCourseName} required, {@code ordering} defaults to ORD270). PROFESSOR and ADMIN
 * accept an empty body ({@code {}}) or none.
 */
public record AccountProfileRequest(
    @Size(max = 255, message = "Degree course must be at most {max} characters")
    String degreeCourseName,

    @Size(max = 100, message = "Curriculum must be at most {max} characters")
    String curriculum,

    @Size(max = 255, message = "ordering must be at most {max} characters")
    String ordering,

    @Valid
    ExternalDegreeRequest externalDegree
) {}
