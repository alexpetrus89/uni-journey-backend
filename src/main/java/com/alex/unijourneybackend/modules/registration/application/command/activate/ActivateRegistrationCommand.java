package com.alex.unijourneybackend.modules.registration.application.command.activate;

import com.alex.unijourneybackend.common.application.bus.command.Command;
import com.alex.unijourneybackend.modules.user.application.readmodel.RegistrationResult;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;

/**
 * {@code POST /api/v1/registration/activation}: the link of the e-mail is opened and the password
 * chosen. {@code registration} is the student or professor registration built from the pending
 * request; it is dispatched (validated and audited) as before.
 */
public record ActivateRegistrationCommand(
    @NotBlank String token,
    @NotNull Command<RegistrationResult> registration
) implements Command<RegistrationResult> {

    @Override
    public String toString() {   // neither the token nor the password belong in a log
        return "ActivateRegistrationCommand[token=***]";
    }
}
