package com.alex.unijourneybackend.modules.auth.web.dto;

import jakarta.validation.constraints.NotNull;

import tools.jackson.databind.JsonNode;

/** Body of {@code POST /api/v1/auth/second-factor/passkey}: {@code credential.toJSON()} of the browser. */
public record PasskeyProofRequest(@NotNull JsonNode credential) {}
