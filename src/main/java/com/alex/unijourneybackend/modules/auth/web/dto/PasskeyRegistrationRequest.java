package com.alex.unijourneybackend.modules.auth.web.dto;

import com.alex.unijourneybackend.modules.mfa.domain.model.Passkey;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import tools.jackson.databind.JsonNode;

/** Body of {@code POST /api/v1/me/second-factor/passkeys}: {@code credential.toJSON()} of the browser and a name for it. */
public record PasskeyRegistrationRequest(@NotBlank @Size(max = Passkey.MAX_LABEL) String label, @NotNull JsonNode credential) {}
