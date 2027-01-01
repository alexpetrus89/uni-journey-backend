package com.alex.unijourneybackend.modules.student.web.dto;

import com.alex.unijourneybackend.modules.student.domain.model.DegreeDeclaration;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/students/{id}/external-degree/rejection}: the student reads the reasons. */
public record DegreeRejectionRequest(@NotNull Long version, @NotBlank @Size(max = DegreeDeclaration.REASONS_MAX_LENGTH) String reasons) {}
