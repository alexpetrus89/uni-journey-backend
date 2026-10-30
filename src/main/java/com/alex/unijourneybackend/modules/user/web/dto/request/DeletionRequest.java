package com.alex.unijourneybackend.modules.user.web.dto.request;

import jakarta.validation.constraints.NotBlank;

public record DeletionRequest(

    @NotBlank(message = "id is required")
    String id,

    @NotBlank(message = "Username is required")
    String username
) {}
