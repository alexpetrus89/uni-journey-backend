package com.alex.unijourneybackend.infrastructure.web.dto;

import java.time.Instant;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonInclude;

// =========================
    // Error response record
    // =========================
    public record ErrorResponse(
        int status,
        String error,
        String message,
        String path,
        Instant timestamp,
        @JsonInclude(JsonInclude.Include.NON_EMPTY)
        Map<String, String> errors
    ) {}
