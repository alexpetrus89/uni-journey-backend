package com.alex.unijourneybackend.modules.student.web.dto;

import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/students/{id}/external-degree/verification}: the version read. */
public record DegreeVerificationRequest(@NotNull Long version) {}
