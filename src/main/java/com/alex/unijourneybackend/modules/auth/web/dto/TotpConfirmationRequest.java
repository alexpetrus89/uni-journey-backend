package com.alex.unijourneybackend.modules.auth.web.dto;

import jakarta.validation.constraints.NotBlank;

/** Body of {@code POST /api/v1/me/second-factor/totp/confirmation}: the first code of the new secret. */
public record TotpConfirmationRequest(@NotBlank String code) {

    @Override
    public String toString() { return "TotpConfirmationRequest[code=******]"; }
}
