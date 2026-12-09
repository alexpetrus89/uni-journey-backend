package com.alex.unijourneybackend.modules.registration.web.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

/** The token of the e-mail link and the password chosen for the new account. */
public record ActivationRequest(
    @NotBlank(message = "Token is mandatory") @Size(max = 100) String token,
    @NotBlank(message = "Password is mandatory") String password,
    @NotBlank(message = "Password confirmation is mandatory") String confirm
) {

    @Override
    public String toString() {
        return "ActivationRequest[token=***]";
    }
}
