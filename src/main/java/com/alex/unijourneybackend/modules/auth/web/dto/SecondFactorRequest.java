package com.alex.unijourneybackend.modules.auth.web.dto;

import com.alex.unijourneybackend.modules.mfa.domain.model.SecondFactorMethod;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/** Body of {@code POST /api/v1/auth/second-factor}. */
public record SecondFactorRequest(@NotNull SecondFactorMethod method, @NotBlank String code) {

    @Override
    public String toString() { return "SecondFactorRequest[method=%s, code=******]".formatted(method); }
}
