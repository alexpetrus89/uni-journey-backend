package com.alex.unijourneybackend.modules.professor.web.dto.request;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** Body of {@code POST /api/v1/me/profiles/professor}. */
public record AddProfessorProfileRequest(
    @NotBlank(message = "Invitation code is required")
    @Size(max = 32, message = "Invitation code is too long")
    String invitationCode
) {}
